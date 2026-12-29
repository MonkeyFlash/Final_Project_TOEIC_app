package com.example.finalproject.vocab;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Lớp hỗ trợ lưu và đọc tiến độ học từ vựng (SharedPreferences + Firestore)
public class VocabProgressHelper {

    public static final String LEARNED_IDS = "learnedVocabularyIds";

    // Lấy SharedPreferences riêng theo tài khoản đang đăng nhập
    private static SharedPreferences getPref(Context context) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        String prefName = "VocabStats";
        if (user != null) {
            prefName = "VocabStats_" + user.getUid();
        }
        return context.getSharedPreferences(prefName, Context.MODE_PRIVATE);
    }

    // Lưu trạng thái đã thuộc / chưa thuộc của 1 từ vựng (gọi khi làm Quiz)
    public static void saveWordLearned(Context context, int topicId, String vocabId, boolean learned) {
        if (context == null || vocabId == null || vocabId.isEmpty()) {
            return;
        }

        // 1. Lưu trên máy bằng SharedPreferences theo từng chủ đề
        SharedPreferences pref = getPref(context);
        String key = "learned_topic_" + topicId;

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

        // 2. Đồng bộ lên Firestore để màn hình Thống kê (Stats) hiển thị đúng số từ đã thuộc
        syncWordToFirestore(vocabId, learned);
    }

    // Đồng bộ 1 từ đã thuộc / chưa thuộc lên Firestore trong document của user
    private static void syncWordToFirestore(String vocabId, boolean learned) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return;
        }

        String uid = user.getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        HashMap<String, Object> data = new HashMap<>();
        if (learned) {
            // Thêm ID từ vựng vào danh sách đã thuộc
            data.put(LEARNED_IDS, FieldValue.arrayUnion(vocabId));
        } else {
            // Xóa ID từ vựng khỏi danh sách đã thuộc
            data.put(LEARNED_IDS, FieldValue.arrayRemove(vocabId));
        }

        db.collection("users")
                .document(uid)
                .set(data, SetOptions.merge());
    }

    // Lấy danh sách ID các từ đã thuộc trong 1 chủ đề
    public static ArrayList<String> getLearnedIdsForTopic(Context context, int topicId) {
        if (context == null) {
            return new ArrayList<>();
        }

        SharedPreferences pref = getPref(context);
        String key = "learned_topic_" + topicId;
        Set<String> savedSet = pref.getStringSet(key, new HashSet<>());

        return new ArrayList<>(savedSet);
    }

    // Đọc danh sách ID các từ đã thuộc từ document user trên Firestore
    public static Set<String> learnedIds(DocumentSnapshot profile) {
        Set<String> result = new HashSet<>();
        if (profile == null || !profile.exists()) {
            return result;
        }

        Object stored = profile.get(LEARNED_IDS);
        if (stored instanceof List) {
            List<?> list = (List<?>) stored;
            for (int i = 0; i < list.size(); i++) {
                Object item = list.get(i);
                if (item instanceof String) {
                    result.add((String) item);
                }
            }
        }
        return result;
    }

    // Đếm số từ đã thuộc của 1 chủ đề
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
