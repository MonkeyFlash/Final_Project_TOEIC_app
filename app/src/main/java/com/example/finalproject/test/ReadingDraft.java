package com.example.finalproject.test;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.Map;

/** Lưu lựa chọn trên máy theo tài khoản và lượt thi, không lưu điểm. */
final class ReadingDraft {
    private final SharedPreferences prefs;

    ReadingDraft(Context context, String uid, String attemptId) {
        prefs = context.getSharedPreferences("reading_draft_" + uid + "_" + attemptId,
                Context.MODE_PRIVATE);
    }

    void choose(int part, String path, String choice) {
        prefs.edit().putString(part + ":" + path, choice).apply();
    }

    boolean isFlagged(int part, String path) {
        return prefs.contains("flag:" + part + ":" + path);
    }

    void toggleFlag(int part, String path, int number) {
        String key = "flag:" + part + ":" + path;
        if (prefs.contains(key)) prefs.edit().remove(key).apply();
        else prefs.edit().putInt(key, number).apply();
    }

    String flaggedQuestions() {
        return AttemptProgress.flagSummary(prefs.getAll());
    }

    void rememberPosition(int part, int index) {
        prefs.edit().putInt("position" + part, index).apply();
    }

    int position(int part) {
        return prefs.getInt("position" + part, 0);
    }

    Map<String, String> choices(DocumentSnapshot attempt, int part) {
        // Đọc được cả lượt cũ đã có đáp án trên Firestore.
        Map<String, String> answers = AttemptProgress.answers(attempt.get("answers.part" + part));
        String prefix = part + ":";
        for (Map.Entry<String, ?> entry : prefs.getAll().entrySet()) {
            if (entry.getKey().startsWith(prefix) && entry.getValue() instanceof String) {
                answers.put(entry.getKey().substring(prefix.length()), (String) entry.getValue());
            }
        }
        return answers;
    }

    void clear() {
        prefs.edit().clear().apply();
    }
}
