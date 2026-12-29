package com.example.finalproject.test;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.firestore.DocumentSnapshot;

import java.util.HashMap;
import java.util.Map;

/** Lưu lựa chọn trên máy theo tài khoản và lượt thi, không lưu điểm. */
final class ReadingDraft {
    private final SharedPreferences prefs;

    ReadingDraft(Context context, String uid, String attemptId) {
        this(context.getSharedPreferences("reading_draft_" + uid + "_" + attemptId,
                Context.MODE_PRIVATE));
    }

    /** Dùng cho unit test offline với SharedPreferences giả. */
    ReadingDraft(SharedPreferences prefs) {
        this.prefs = prefs;
    }

    void choose(int part, String path, String choice) {
        // Key gồm Part + document path vì các unit có thể trùng ID câu con; giá trị chỉ là
        // lựa chọn hiện tại, còn điểm chỉ được tính trong MockSubmission lúc nộp chung.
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

    /** Đánh dấu unit Listening đã bắt đầu phát; cờ bền qua điều hướng để khóa nghe lại. */
    void markAudioPlayed(int part, String unitKey) {
        prefs.edit().putBoolean("played:" + part + ":" + unitKey, true).apply();
    }

    boolean isAudioPlayed(int part, String unitKey) {
        return prefs.getBoolean("played:" + part + ":" + unitKey, false);
    }

    Map<String, String> choices(DocumentSnapshot attempt, int part) {
        // Đọc được cả lượt cũ đã có đáp án trên Firestore.
        return mergeChoices(AttemptProgress.answers(attempt.get("answers.part" + part)), part);
    }

    /** Chỉ đáp án lưu local (dùng khi mở lại màn làm bài). */
    Map<String, String> localChoices(int part) {
        return mergeChoices(null, part);
    }

    Map<String, String> mergeChoices(Map<String, String> remote, int part) {
        // Hub truyền đáp án đã đọc từ attempt làm nền; ghi đè bằng SharedPreferences local
        // để giữ lần chọn mới chưa kịp ghi Firestore. Chỉ lấy key có prefix đúng Part.
        Map<String, String> answers = remote == null
                ? new HashMap<>() : new HashMap<>(remote);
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
