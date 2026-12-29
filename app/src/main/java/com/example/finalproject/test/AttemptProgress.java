package com.example.finalproject.test;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * Quy đổi tiến độ bản nháp sang số câu của từng Part; Listening P3/P4 dùng full document path
 * để phân biệt câu con trùng ID nằm trong hai passage khác nhau.
 */
final class AttemptProgress {
    private static final int[] TOTAL = {0, 6, 25, 39, 30, 30, 16, 54};

    static int total(int part) {
        return TOTAL[part];
    }

    static String flagSummary(Map<String, ?> draft) {
        StringBuilder text = new StringBuilder();
        for (int part = 1; part < TOTAL.length; part++) {
            String prefix = "flag:" + part + ":";
            TreeSet<Integer> numbers = new TreeSet<>();
            for (Map.Entry<String, ?> entry : draft.entrySet()) {
                if (entry.getKey().startsWith(prefix) && entry.getValue() instanceof Integer) {
                    int number = (Integer) entry.getValue();
                    if (number > 0 && number <= total(part)) numbers.add(number);
                }
            }
            if (numbers.isEmpty()) continue;
            if (text.length() > 0) text.append('\n');
            text.append("Part ").append(part).append(" · Câu ");
            for (int number : numbers) {
                if (number != numbers.first()) text.append(", ");
                text.append(number);
            }
        }
        return text.toString();
    }

    static Map<String, String> answers(Object raw) {
        Map<String, String> result = new HashMap<>();
        if (raw instanceof Map) {
            for (Map.Entry<?, ?> entry : ((Map<?, ?>) raw).entrySet()) {
                if (entry.getKey() instanceof String && entry.getValue() instanceof String
                        && ((String) entry.getValue()).matches("[A-D]")) {
                    result.put((String) entry.getKey(), (String) entry.getValue());
                }
            }
        }
        return result;
    }

    static String status(int part, int answered) {
        if (answered == 0) return "Chưa làm";
        int left = total(part) - answered;
        return left <= 0 ? "Đã làm" : "Còn " + left + " câu\nchưa trả lời";
    }

    static boolean validPath(int testId, int part, String path) {
        String prefix = String.format(Locale.US, "mock_tests/test%02d/part%02d/", testId, part);
        if (!path.startsWith(prefix)) return false;
        String relative = path.substring(prefix.length());
        if (part == 1 || part == 2) return relative.matches("q\\d+");
        if (part == 3 || part == 4) return relative.matches("q\\d+/questions/q\\d+");
        if (part == 5) return relative.matches("[^/]+");
        if (part == 6 || part == 7) {
            String collection = part == 6 ? "questions_part6" : "question_part7";
            return relative.matches("[^/]+/" + collection + "/[^/]+");
        }
        return false;
    }

    static int score(Map<String, String> choices, Map<String, String> key) {
        int correct = 0;
        for (Map.Entry<String, String> answer : choices.entrySet()) {
            String expected = key.get(answer.getKey());
            if (expected == null || !expected.trim().matches("[a-dA-D]")) {
                throw new IllegalStateException("Thiếu đáp án đúng. Vui lòng kiểm tra lại đề.");
            }
            if (answer.getValue().equalsIgnoreCase(expected.trim())) correct++;
        }
        return correct;
    }
}
