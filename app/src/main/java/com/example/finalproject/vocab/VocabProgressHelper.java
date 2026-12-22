package com.example.finalproject.vocab;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;

// Lớp hỗ trợ lưu và đọc tiến độ học từ vựng trên Firebase Firestore
public class VocabProgressHelper {

    // Interface nhận kết quả sau khi lưu tiến độ
    public interface OnSaveCallback {
        void onComplete(boolean success, String errorMessage);
    }

    // Interface nhận danh sách ID các từ đã học của 1 chủ đề
    public interface OnLearnedIdsCallback {
        void onResult(ArrayList<String> learnedIds);
    }

    // Interface nhận mảng số từ đã học theo từng chủ đề (chỉ số 1..5)
    public interface OnTopicCountsCallback {
        void onResult(int[] learnedCountsByTopic);
    }

    // Lưu trạng thái học của 1 từ vựng lên Firestore (users/{uid}/vocab_progress/{vocabId})
    public static void saveWordProgress(
            String vocabId,
            int topicId,
            String word,
            boolean learned,
            String status,
            long nextReviewAt,
            OnSaveCallback callback
    ) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            if (callback != null) {
                callback.onComplete(false, "Bạn chưa đăng nhập tài khoản");
            }
            return;
        }
        if (vocabId == null || vocabId.isEmpty()) {
            if (callback != null) {
                callback.onComplete(false, "Không tìm thấy mã từ vựng");
            }
            return;
        }

        String safeWord = word != null ? word : "";
        String safeStatus = status;
        if (safeStatus == null || safeStatus.isEmpty()) {
            if (learned) {
                safeStatus = "learned";
            } else {
                safeStatus = "unlearned";
            }
        }

        HashMap<String, Object> data = new HashMap<>();
        data.put("vocabId", vocabId);
        data.put("topic", topicId);
        data.put("word", safeWord);
        data.put("learned", learned);
        data.put("status", safeStatus);
        data.put("nextReviewAt", nextReviewAt);
        data.put("updatedAt", FieldValue.serverTimestamp());

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users")
                .document(user.getUid())
                .collection("vocab_progress")
                .document(vocabId)
                .set(data, SetOptions.merge())
                .addOnSuccessListener(unused -> {
                    if (callback != null) {
                        callback.onComplete(true, null);
                    }
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onComplete(false, e.getMessage());
                    }
                });
    }

    // Lấy danh sách ID các từ đã học trong 1 chủ đề
    public static void loadLearnedIdsForTopic(int topicId, OnLearnedIdsCallback callback) {
        ArrayList<String> ids = new ArrayList<>();
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onResult(ids);
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users")
                .document(user.getUid())
                .collection("vocab_progress")
                .whereEqualTo("topic", topicId)
                .whereEqualTo("learned", true)
                .get()
                .addOnSuccessListener(snapshots -> {
                    for (DocumentSnapshot doc : snapshots) {
                        ids.add(doc.getId());
                    }
                    callback.onResult(ids);
                })
                .addOnFailureListener(e -> callback.onResult(ids));
    }

    // Đếm số từ đã học của từng chủ đề (từ topic 1 đến topic 5)
    public static void loadLearnedCountsByTopic(OnTopicCountsCallback callback) {
        int[] counts = new int[6]; // Dùng chỉ số 1..5 tương ứng 5 chủ đề
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            callback.onResult(counts);
            return;
        }

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users")
                .document(user.getUid())
                .collection("vocab_progress")
                .whereEqualTo("learned", true)
                .get()
                .addOnSuccessListener(snapshots -> {
                    for (DocumentSnapshot doc : snapshots) {
                        Long topicLong = doc.getLong("topic");
                        if (topicLong != null) {
                            int topic = topicLong.intValue();
                            if (topic >= 1 && topic <= 5) {
                                counts[topic] = counts[topic] + 1;
                            }
                        }
                    }
                    callback.onResult(counts);
                })
                .addOnFailureListener(e -> callback.onResult(counts));
    }

    // Lưu lịch sử kết quả bài Quiz từ vựng lên Firestore
    public static void saveQuizResult(int topicId, String topicName, int score, int total) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        HashMap<String, Object> data = new HashMap<>();
        data.put("topic", topicId);
        data.put("topicName", topicName != null ? topicName : "");
        data.put("score", score);
        data.put("total", total);
        data.put("createdAt", FieldValue.serverTimestamp());

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("users")
                .document(user.getUid())
                .collection("vocab_quiz_history")
                .add(data);
    }
}
