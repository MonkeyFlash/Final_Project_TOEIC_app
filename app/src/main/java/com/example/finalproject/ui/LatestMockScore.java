package com.example.finalproject.ui;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

final class LatestMockScore {
    private static final int PAGE_SIZE = 5;

    static Task<Long> load(String uid) {
        Query results = FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("mock_test_results").orderBy("submittedAt", Query.Direction.DESCENDING);
        return readPage(results);
    }

    private static Task<Long> readPage(Query query) {
        return query.limit(PAGE_SIZE).get().onSuccessTask(page -> {
            for (DocumentSnapshot attempt : page) {
                if (attempt.get("submittedAt") == null) return Tasks.forResult(null);
                Object score = attempt.get("totalScore");
                if ("completed".equals(attempt.getString("status")) && score instanceof Number) {
                    return Tasks.forResult(((Number) score).longValue());
                }
            }
            return page.size() == PAGE_SIZE
                    ? readPage(query.startAfter(page.getDocuments().get(PAGE_SIZE - 1)))
                    : Tasks.forResult(null);
        });
    }
}
