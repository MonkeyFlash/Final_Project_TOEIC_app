package com.example.finalproject.vocab;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

// Lớp hỗ trợ lưu và đọc tiến độ học từ vựng bằng SharedPreferences
public class VocabProgressHelper {

    // Lấy SharedPreferences riêng theo tài khoản đang đăng nhập
    private static SharedPreferences getPref(Context context) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String prefName = "VocabStats";
        if (user != null) {
            prefName = "VocabStats_" + user.getUid();
        }
        return context.getSharedPreferences(prefName, Context.MODE_PRIVATE);
    }

    // Lưu trạng thái đã học / chưa học của 1 từ vựng vào SharedPreferences
    public static void saveWordLearned(Context context, int topicId, String vocabId, boolean learned) {
        if (context == null || vocabId == null || vocabId.isEmpty()) {
            return;
        }

        SharedPreferences pref = getPref(context);
        String key = "learned_topic_" + topicId;

        // Tạo bản sao mới từ Set cũ để thêm hoặc xóa từ vựng
        Set<String> oldSet = pref.getStringSet(key, new HashSet<>());
        Set<String> newSet = new HashSet<>(oldSet);

        if (learned) {
            newSet.add(vocabId);
        } else {
            newSet.remove(vocabId);
        }

        SharedPreferences.Editor editor = pref.edit();
        editor.putStringSet(key, newSet);
        editor.apply();
    }

    // Lấy danh sách ID các từ đã học trong 1 chủ đề
    public static ArrayList<String> getLearnedIdsForTopic(Context context, int topicId) {
        if (context == null) {
            return new ArrayList<>();
        }

        SharedPreferences pref = getPref(context);
        String key = "learned_topic_" + topicId;
        Set<String> savedSet = pref.getStringSet(key, new HashSet<>());

        return new ArrayList<>(savedSet);
    }

    public static final String LEARNED_IDS = "learnedVocabularyIds";

    public static java.util.Set<String> learnedIds(com.google.firebase.firestore.DocumentSnapshot profile) {
        java.util.Set<String> result = new HashSet<>();
        Object stored = profile.get(LEARNED_IDS);
        if (stored instanceof java.util.List<?>) {
            for (Object id : (java.util.List<?>) stored) {
                if (id instanceof String) result.add((String) id);
            }
        }
        return result;
    }

    // Đếm số từ đã học của 1 chủ đề
    public static int getLearnedCountForTopic(Context context, int topicId) {
        if (context == null) {
            return 0;
        }

        SharedPreferences pref = getPref(context);
        String key = "learned_topic_" + topicId;
        Set<String> savedSet = pref.getStringSet(key, new HashSet<>());

        return savedSet.size();
    }

    // Cộng dồn kết quả bài Quiz từ vựng (giống cách lưu ReadingStats và ListeningStats)
    public static void saveQuizResult(Context context, int score, int total) {
        if (context == null) {
            return;
        }

        SharedPreferences pref = getPref(context);
        int oldTotal = pref.getInt("quiz_total_questions", 0);
        int oldCorrect = pref.getInt("quiz_total_correct", 0);

        SharedPreferences.Editor editor = pref.edit();
        editor.putInt("quiz_total_questions", oldTotal + total);
        editor.putInt("quiz_total_correct", oldCorrect + score);
        editor.apply();
    }
}
