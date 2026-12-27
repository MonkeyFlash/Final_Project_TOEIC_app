package com.example.finalproject.test;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Chỉ đọc đáp án đúng để chấm khi người dùng xác nhận nộp chung. */
final class ReadingSubmission {
    private final DocumentSnapshot attempt;
    private final int testId;
    private final FirebaseFirestore db;

    private final Map<Integer, Map<String, String>> responses = new HashMap<>();

    ReadingSubmission(DocumentSnapshot attempt, int testId, ReadingDraft draft) {
        this.attempt = attempt;
        this.testId = testId;
        this.db = attempt.getReference().getFirestore();
        for (int part = 5; part <= 7; part++) {
            responses.put(part, draft.choices(attempt, part));
        }
    }

    private Map<String, String> choices(int part) {
        return responses.get(part);
    }

    String summary() {
        StringBuilder text = new StringBuilder("Reading (Part 5–7)\n");
        for (int part = 5; part <= 7; part++) {
            int n = choices(part).size();
            text.append("\nPart ").append(part).append(": ");
            if (n == 0 && attempt.get("part" + part) != null) {
                text.append("Giữ kết quả cũ");
            } else {
                text.append(AttemptProgress.total(part) - n).append(" câu chưa trả lời");
            }
        }
        return text + "\n\nListening chưa có trong bản này. Câu bỏ trống không được tính điểm."
                + " Sau khi nộp, bạn không thể sửa lượt này.";
    }

    Task<String> submit() {
        List<Task<DocumentSnapshot>> reads = new ArrayList<>();
        for (int part = 5; part <= 7; part++) {
            Map<String, String> answers = choices(part);
            if (answers.size() > AttemptProgress.total(part)) {
                return Tasks.forException(new IllegalStateException("Thừa câu trả lời ở Part " + part));
            }
            for (String path : answers.keySet()) {
                if (!AttemptProgress.validPath(testId, part, path)) {
                    return Tasks.forException(new IllegalStateException("Sai đường dẫn câu hỏi Part " + part));
                }
                reads.add(db.document(path).get(Source.SERVER));
            }
        }
        return Tasks.whenAll(reads).onSuccessTask(unused -> {
            Map<String, String> key = new HashMap<>();
            for (Task<DocumentSnapshot> read : reads) {
                DocumentSnapshot question = read.getResult();
                key.put(question.getReference().getPath(), question.getString("correctAnswer"));
            }
            Map<String, Object> updates = new HashMap<>();
            int total = 0;
            StringBuilder result = new StringBuilder();
            for (int part = 5; part <= 7; part++) {
                Map<String, String> answers = choices(part);
                Long previous = attempt.getLong("part" + part);
                int correct = answers.isEmpty() && previous != null
                        ? previous.intValue() : AttemptProgress.score(answers, key);
                updates.put("part" + part, correct);
                updates.put("answers.part" + part, answers);
                total += correct;
                result.append("Part ").append(part).append(": ").append(correct)
                        .append("/").append(AttemptProgress.total(part)).append("\n");
            }
            // Số câu đúng chưa phải điểm TOEIC quy đổi dùng cho Home.
            updates.put("readingCorrect", total);
            updates.put("status", "completed");
            updates.put("submittedAt", FieldValue.serverTimestamp());
            String message = result + "\nReading: " + total + "/100 câu đúng";
            return db.runTransaction(transaction -> {
                DocumentSnapshot current = transaction.get(attempt.getReference());
                if (!"in_progress".equals(current.getString("status"))
                        || !Objects.equals(current.get("answers"), attempt.get("answers"))) {
                    throw new IllegalStateException("Lượt thi đã thay đổi. Vui lòng kiểm tra lại.");
                }
                transaction.update(attempt.getReference(), updates);
                return message;
            });
        });
    }
}
