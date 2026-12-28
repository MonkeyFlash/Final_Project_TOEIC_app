package com.example.finalproject.listening;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.StringRes;

import com.example.finalproject.R;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public class ListeningRepository {
    public interface Callback {
        void loaded(ListeningSession session);
        void failed(String message);
    }

    public interface MockCallback {
        void loaded(List<ListeningSession> sample);
        void failed(String message);
    }

    public void loadMock(List<ListeningMockWindow> windows, MockCallback callback) {
        List<Task<ListeningSession>> reads = new ArrayList<>();
        for (ListeningMockWindow window : windows) {
            Task<ListeningSession> read = FirebaseFirestore.getInstance()
                    .collection("questions_part" + window.part).document(window.documentId).get(Source.SERVER)
                    .onSuccessTask(document -> {
                        ListeningCatalogEntry entry = document.exists() ? ListeningCatalogEntry.read(
                                window.part, document.getId(), document.getData()) : null;
                        return entry == null ? Tasks.forResult(null) : resolve(entry);
                    });
            reads.add(read);
        }
        Tasks.whenAll(reads).addOnSuccessListener(ignored -> {
            List<ListeningSession> ordered = new ArrayList<>();
            for (int i = 0; i < reads.size(); i++) {
                ListeningSession unit = reads.get(i).getResult();
                if (!windows.get(i).matchesSession(unit)) {
                    callback.failed("Bài mô phỏng thiếu câu hỏi hoặc dữ liệu đã thay đổi.");
                    return;
                }
                ordered.add(windows.get(i).forMock(unit));
            }
            callback.loaded(Collections.unmodifiableList(ordered));
        }).addOnFailureListener(error -> callback.failed(loadError(error)));
    }

    // Explicit demo selection keeps unreviewed drafts out of any future production query.
    private static final String[] DEMO_IDS = {"", "demo_zenlish_2026_test1_85514",
            "demo_zenlish_2026_test1_85552", "demo_zenlish_2026_test1_85631",
            "demo_zenlish_2026_test1_86218"};

    public interface CatalogCallback {
        void loaded(Catalog catalog);
        void failed(@StringRes int message);
        void timedOut(@StringRes int message);
    }

    public interface AttemptCallback {
        void loaded(ListeningAttempt attempt);
        void failed(@StringRes int message, int part);

        default void failed(@StringRes int message) { failed(message, 0); }
    }

    static final int YBM_TEST_COUNT = 10;

    public static final class Catalog {
        public final List<ListeningCatalogEntry> entries;
        public final boolean serverEmpty;
        private final int part;

        private Catalog(int part, QuerySnapshot result) {
            this.part = part;
            serverEmpty = result.isEmpty();
            List<ListeningCatalogEntry> validParents = new ArrayList<>();
            for (DocumentSnapshot document : result.getDocuments()) {
                ListeningCatalogEntry entry = ListeningCatalogEntry.read(
                        part, document.getId(), document.getData());
                if (entry != null) validParents.add(entry);
            }
            entries = ybmEntries(validParents);
        }

        Catalog(int part, List<ListeningCatalogEntry> entries) {
            this.part = part;
            serverEmpty = entries.isEmpty();
            this.entries = ybmEntries(entries);
        }

        private List<ListeningCatalogEntry> ybmEntries(List<ListeningCatalogEntry> entries) {
            List<ListeningCatalogEntry> ordered = new ArrayList<>(entries);
            ordered.removeIf(entry -> entry.ybmNumber == 0);
            ordered.sort(Comparator.comparingInt((ListeningCatalogEntry entry) -> entry.ybmNumber)
                    .thenComparing(entry -> entry.documentId));
            // While t11-t20 and t01-t10 coexist, keep the canonical copy of each unit.
            List<ListeningCatalogEntry> deduped = new ArrayList<>(ordered.size());
            Set<String> seen = new HashSet<>();
            for (ListeningCatalogEntry entry : ordered) {
                if (seen.add(part + "/" + entry.ybmNumber + "/" + entry.firstNumber)) {
                    deduped.add(entry);
                }
            }
            return Collections.unmodifiableList(deduped);
        }
    }

    private static final String INVALID_UNIT = "Bài nghe thiếu câu hỏi hoặc dữ liệu câu hỏi không hợp lệ.";
    private static final long CATALOG_RETRY_TIMEOUT_MS = 15_000;
    private static final long CATALOG_RETRY_AFTER_TIMEOUT_MS = 35_000;
    private static final String CONNECTION_ERROR =
            "Không kết nối được dữ liệu bài nghe. Hãy kiểm tra mạng và thử lại.";

    private Query catalogQuery(int part) {
        return FirebaseFirestore.getInstance().collection("questions_part" + part)
                .orderBy(FieldPath.documentId()).startAt("t01_").endAt("t20_\uf8ff");
    }

    public void loadCatalog(int part, CatalogCallback callback) {
        if (part < 1 || part > 4) { callback.failed(R.string.listening_invalid_part); return; }
        catalogQuery(part).get(Source.SERVER)
                .addOnSuccessListener(result -> callback.loaded(new Catalog(part, result)))
                .addOnFailureListener(error -> callback.failed(loadErrorResource(error)));
    }

    /** Keep this query alive during the SDK's reconnect backoff, up to a UI deadline. */
    public Runnable retryCatalog(int part, boolean previousRetryTimedOut, CatalogCallback callback) {
        if (part < 1 || part > 4) {
            callback.failed(R.string.listening_invalid_part);
            return () -> {};
        }
        Handler main = new Handler(Looper.getMainLooper());
        class PendingRead implements EventListener<QuerySnapshot>, Runnable {
            ListenerRegistration registration;
            boolean finished;

            @Override public void onEvent(QuerySnapshot result, FirebaseFirestoreException error) {
                if (finished) return;
                if (error == null && (result == null || result.getMetadata().isFromCache())) return;
                cancel();
                if (error != null) callback.failed(loadErrorResource(error));
                else callback.loaded(new Catalog(part, result));
            }

            @Override public void run() {
                if (finished) return;
                cancel();
                callback.timedOut(R.string.listening_connection_error);
            }

            void cancel() {
                if (finished) return;
                finished = true;
                main.removeCallbacks(this);
                registration.remove();
            }
        }
        PendingRead pending = new PendingRead();
        pending.registration = catalogQuery(part).addSnapshotListener(MetadataChanges.INCLUDE, pending);
        // An earlier retry can leave the shared SDK channel deeper in reconnect backoff.
        main.postDelayed(pending, previousRetryTimedOut
                ? CATALOG_RETRY_AFTER_TIMEOUT_MS : CATALOG_RETRY_TIMEOUT_MS);
        return pending::cancel;
    }

    public void loadUnit(ListeningCatalogEntry entry, Callback callback) {
        resolve(entry).addOnSuccessListener(session -> {
            if (session == null) callback.failed(INVALID_UNIT);
            else callback.loaded(session);
        }).addOnFailureListener(error -> callback.failed(loadError(error)));
    }

    public void loadRandom(Catalog catalog, int count, Random random, AttemptCallback callback) {
        if (count < 1 || count > ListeningAttempt.catalogLimit(catalog.part)) {
            callback.failed(R.string.listening_invalid_count);
            return;
        }
        List<ListeningCatalogEntry> candidates = new ArrayList<>(catalog.entries);
        Collections.shuffle(candidates, random);
        fillAttempt(catalog.part, count, candidates, 0, new ArrayList<>(), new HashSet<>(), true, callback);
    }

    void loadMulti(int[] counts, Random random, AttemptCallback callback) {
        int parts = 0;
        for (int part = 1; part <= 4; part++) {
            if (counts[part] < 0 || counts[part] > ListeningAttempt.catalogLimit(part)) {
                callback.failed(R.string.listening_invalid_count);
                return;
            }
            if (counts[part] > 0) parts++;
        }
        if (parts < 2) {
            callback.failed(R.string.listening_invalid_parts);
            return;
        }
        loadMultiPart(counts.clone(), 1, random, new ArrayList<>(), new HashSet<>(), callback);
    }

    private void loadMultiPart(int[] counts, int from, Random random, List<ListeningSession> units,
                               Set<String> audioPaths, AttemptCallback callback) {
        int next = from;
        while (next <= 4 && counts[next] == 0) next++;
        if (next > 4) {
            ListeningAttempt attempt = new ListeningAttempt(0, units);
            if (attempt.isValid()) callback.loaded(attempt);
            else callback.failed(R.string.listening_invalid_unit);
            return;
        }
        final int part = next;
        loadCatalog(part, new CatalogCallback() {
            public void loaded(Catalog catalog) {
                List<ListeningCatalogEntry> candidates = new ArrayList<>(catalog.entries);
                Collections.shuffle(candidates, random);
                fillAttempt(part, counts[part], candidates, 0, new ArrayList<>(), audioPaths, false,
                        new AttemptCallback() {
                            public void loaded(ListeningAttempt attempt) {
                                for (int i = 0; i < attempt.unitCount(); i++) units.add(attempt.unit(i));
                                loadMultiPart(counts, part + 1, random, units, audioPaths, callback);
                            }

                            public void failed(int reason, int ignoredPart) { fail(reason); }
                        });
            }

            public void failed(int reason) { fail(reason); }
            public void timedOut(int reason) { fail(reason); }

            private void fail(int reason) { callback.failed(reason, part); }
        });
    }

    public void loadTest(Catalog catalog, int ybmNumber, AttemptCallback callback) {
        List<ListeningCatalogEntry> selected = new ArrayList<>();
        for (ListeningCatalogEntry entry : catalog.entries) {
            if (entry.ybmNumber == ybmNumber) selected.add(entry);
        }
        int count = ListeningAttempt.unitLimit(catalog.part);
        if (selected.size() != count) {
            callback.failed(R.string.listening_incomplete_test);
            return;
        }
        int[] firstQuestions = {0, 1, 7, 32, 71};
        for (int i = 0; i < count; i++) {
            int expected = firstQuestions[catalog.part] + i * (catalog.part <= 2 ? 1 : 3);
            if (selected.get(i).firstNumber != expected) {
                callback.failed(R.string.listening_incomplete_test);
                return;
            }
        }
        fillAttempt(catalog.part, count, selected, 0, new ArrayList<>(), null, false, callback);
    }

    private void fillAttempt(int part, int count, List<ListeningCatalogEntry> candidates, int offset,
                            List<ListeningSession> units, Set<String> audioPaths, boolean allowPartial,
                            AttemptCallback callback) {
        int remaining = count - units.size();
        if (remaining == 0 || offset == candidates.size()) {
            if (remaining > 0 && (!allowPartial || units.isEmpty())) {
                callback.failed(R.string.listening_insufficient_questions);
            } else {
                ListeningAttempt attempt = new ListeningAttempt(part, units);
                if (attempt.isValid()) callback.loaded(attempt);
                else callback.failed(R.string.listening_invalid_unit);
            }
            return;
        }

        int end = offset + Math.min(20, Math.min(remaining, candidates.size() - offset));
        List<Task<ListeningSession>> batch = new ArrayList<>();
        for (int i = offset; i < end; i++) batch.add(resolve(candidates.get(i)));
        Tasks.whenAll(batch).addOnSuccessListener(ignored -> {
            // Walk the shuffled order rather than the order in which the reads finished.
            for (Task<ListeningSession> task : batch) {
                ListeningSession unit = task.getResult();
                if (unit != null && claimAudio(audioPaths, unit)) {
                    units.add(unit);
                }
            }
            fillAttempt(part, count, candidates, end, units, audioPaths, allowPartial, callback);
        }).addOnFailureListener(error -> callback.failed(loadErrorResource(error)));
    }

    static boolean claimAudio(Set<String> audioPaths, ListeningSession unit) {
        return audioPaths == null || audioPaths.add(ListeningAttempt.audioPath(unit.audioUrl));
    }

    Task<ListeningSession> resolve(ListeningCatalogEntry entry) {
        if (entry.part <= 2) return Tasks.forResult(entry.resolve(Collections.emptyMap()));
        return FirebaseFirestore.getInstance().collection("questions_part" + entry.part)
                .document(entry.documentId).collection("questions").limit(4).get(Source.SERVER)
                .onSuccessTask(result -> {
                    Map<String, Map<String, Object>> children = new HashMap<>();
                    for (DocumentSnapshot document : result.getDocuments()) {
                        children.put(document.getId(), document.getData());
                    }
                    return Tasks.forResult(entry.resolve(children));
                });
    }

    /** Explicit legacy demo entry point. The current catalog never calls it. */
    public void loadDemo(int part, Callback callback) {
        if (part < 1 || part > 4) { callback.failed("Part không hợp lệ."); return; }
        FirebaseFirestore.getInstance().collection("listening_part" + part)
                .document(DEMO_IDS[part]).get()
                .addOnSuccessListener(document -> {
                    if (!document.exists()) { callback.failed("Chưa có bài demo cho Part này."); return; }
                    deliver(part, document, "draft", callback);
                })
                .addOnFailureListener(error -> callback.failed(loadError(error)));
    }

    private void deliver(int part, DocumentSnapshot document, String expectedStatus, Callback callback) {
        ListeningSession session = validSession(part, document, expectedStatus);
        if (session == null) callback.failed("Bài nghe đã bị gỡ hoặc dữ liệu bài nghe không hợp lệ.");
        else callback.loaded(session);
    }

    private ListeningSession validSession(int part, DocumentSnapshot document, String expectedStatus) {
        try {
            if (!document.exists() || !expectedStatus.equals(document.getString("status"))
                    || !Long.valueOf(part).equals(document.getLong("part"))) return null;
            ListeningSession session = map(part, document);
            return session != null && session.isValid() ? session : null;
        } catch (RuntimeException malformedDocument) {
            return null;
        }
    }

    private static String loadError(Exception error) {
        int message = loadErrorResource(error);
        if (message == R.string.listening_permission_error) {
            return "Không có quyền đọc bài nghe. Hãy kiểm tra đăng nhập và thử lại.";
        }
        if (message == R.string.listening_connection_error) return CONNECTION_ERROR;
        return "Không tải được bài nghe. Hãy thử lại.";
    }

    @StringRes
    private static int loadErrorResource(Exception error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (!(cause instanceof FirebaseFirestoreException)) continue;
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) cause).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED
                    || code == FirebaseFirestoreException.Code.UNAUTHENTICATED) {
                return R.string.listening_permission_error;
            }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE
                    || code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return R.string.listening_connection_error;
            }
        }
        return R.string.listening_load_error;
    }

    private ListeningSession map(int part, DocumentSnapshot document) {
        switch (part) {
            case 1: {
                ListeningPart1Question q = document.toObject(ListeningPart1Question.class);
                return q == null ? null : new ListeningSession(part, document.getId(), q.title,
                        q.audioUrl, q.audioText, q.imageUrl, q.status, Collections.singletonList(q));
            }
            case 2: {
                ListeningPart2Question q = document.toObject(ListeningPart2Question.class);
                return q == null ? null : new ListeningSession(part, document.getId(), q.title,
                        q.audioUrl, q.audioText, q.imageUrl, q.status, Collections.singletonList(q));
            }
            case 3: {
                ListeningPart3Set set = document.toObject(ListeningPart3Set.class);
                return set == null ? null : new ListeningSession(part, document.getId(), set.title,
                        set.audioUrl, set.audioText, set.imageUrl, set.status, set.questions);
            }
            case 4: {
                ListeningPart4Set set = document.toObject(ListeningPart4Set.class);
                return set == null ? null : new ListeningSession(part, document.getId(), set.title,
                        set.audioUrl, set.audioText, set.imageUrl, set.status, set.questions);
            }
            default: return null;
        }
    }
}
