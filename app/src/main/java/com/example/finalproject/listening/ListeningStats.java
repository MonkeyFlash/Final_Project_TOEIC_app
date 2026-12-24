package com.example.finalproject.listening;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldPath;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;

/** Main-thread coordinator for UID-scoped totals and unsynced counter increments. */
public final class ListeningStats {
    private static final String CORRECT = "listening_correct_questions";
    private static final String TOTAL = "listening_total_questions";
    private static final String WATERMARKS = "listening_counter_watermarks";
    private static final String LEGACY_TOTAL = "total_questions";
    private static final String LEGACY_CORRECT = "total_correct";
    private static ListeningStats instance;

    interface Observer {
        void updated(long correct, long total);
    }

    private final SharedPreferences guest;
    private final SharedPreferences accounts;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<Observer> observers = new ArrayList<>();
    private final Runnable retry = this::sync;
    private final String installation;
    private ListenerRegistration accountListener;
    private String uid;
    private int generation;
    private boolean syncing;
    private boolean serverReady;

    private ListeningStats(Context context) {
        guest = context.getSharedPreferences("ListeningStats", Context.MODE_PRIVATE);
        accounts = context.getSharedPreferences("ListeningAccountStats", Context.MODE_PRIVATE);
        String saved = accounts.getString("installation", null);
        installation = saved == null ? UUID.randomUUID().toString() : saved;
        if (saved == null) accounts.edit().putString("installation", installation).apply();
    }

    public static ListeningStats get(Context context) {
        if (instance == null) {
            instance = new ListeningStats(context.getApplicationContext());
            FirebaseAuth.getInstance().addAuthStateListener(auth -> instance.selectAccount(currentUid()));
        }
        instance.selectAccount(currentUid());
        return instance;
    }

    static String currentUid() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null ? null : user.getUid();
    }

    void observe(Observer observer) {
        selectAccount(currentUid());
        observers.add(observer);
        publish();
    }

    void remove(Observer observer) {
        observers.remove(observer);
    }

    boolean record(String attemptId, int correct, int total) {
        selectAccount(currentUid());
        if (attemptId == null || total <= 0 || correct < 0 || correct > total) return false;
        if (uid == null) {
            String receipt = "counted:" + attemptId;
            if (guest.contains(receipt) || attemptId.equals(guest.getString("last_attempt_id", null))) return true;
            boolean written = guest.edit()
                    .putInt(LEGACY_CORRECT, guest.getInt(LEGACY_CORRECT, 0) + correct)
                    .putInt(LEGACY_TOTAL, guest.getInt(LEGACY_TOTAL, 0) + total)
                    .putBoolean(receipt, true).commit();
            publish();
            return written;
        }

        String key = prefix(uid);
        String receipt = key + "counted:" + attemptId;
        if (accounts.contains(receipt)) return true;

        long sequence = accounts.getLong(key + "sequence", 0L) + 1;
        // Store the receipt and pending delta together. Once confirmed, only the opaque receipt remains.
        boolean written = accounts.edit().putBoolean(receipt, true)
                .putLong(key + "sequence", sequence)
                .putLong(key + "pending:" + sequence, ((long) correct << 32) | total)
                .commit();
        if (written) {
            publish();
            sync();
        }
        return written;
    }

    private void selectAccount(String nextUid) {
        if (Objects.equals(uid, nextUid)) return;
        if (accountListener != null) accountListener.remove();
        main.removeCallbacks(retry);
        uid = nextUid;
        int selected = ++generation;
        syncing = false;
        serverReady = false;
        if (nextUid != null) {
            accountListener = user(nextUid).addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, error) -> {
                if (selected != generation || !nextUid.equals(currentUid())) return;
                if (error != null) {
                    Log.w("ListeningStats", "Account counters unavailable", error);
                    serverReady = false;
                    return;
                }
                serverReady = snapshot != null && !snapshot.getMetadata().isFromCache()
                        && !snapshot.getMetadata().hasPendingWrites();
                if (serverReady) {
                    confirm(nextUid, snapshot);
                    sync();
                }
            });
        }
        publish();
    }

    private void confirm(String owner, DocumentSnapshot snapshot) {
        long applied = appliedThrough(snapshot);
        String key = prefix(owner);
        SharedPreferences.Editor edit = accounts.edit()
                .putLong(key + CORRECT, number(snapshot.get(CORRECT)))
                .putLong(key + TOTAL, number(snapshot.get(TOTAL)));
        for (long sequence : pending(owner).headMap(applied, true).keySet()) {
            edit.remove(key + "pending:" + sequence);
        }
        edit.apply();
        publish();
    }

    private void sync() {
        String owner = uid;
        if (!serverReady || syncing || owner == null || !owner.equals(currentUid())) return;
        TreeMap<Long, Long> batch = pending(owner);
        if (batch.isEmpty()) return;
        main.removeCallbacks(retry);
        syncing = true;
        int selected = generation;
        DocumentReference doc = user(owner);
        // The watermark belongs to this installation and UID. Retrying a committed transaction
        // after a crash is safe, including when a later batch has already advanced the watermark.
        db.runTransaction(transaction -> {
            if (!owner.equals(currentUid())) {
                throw new FirebaseFirestoreException("Listening account changed",
                        FirebaseFirestoreException.Code.ABORTED);
            }
            DocumentSnapshot snapshot = transaction.get(doc);
            Map<Long, Long> uncounted = batch.tailMap(appliedThrough(snapshot), false);
            if (!uncounted.isEmpty()) {
                long correct = 0, total = 0;
                for (long packed : uncounted.values()) {
                    correct += (int) (packed >>> 32);
                    total += (int) packed;
                }
                Map<String, Object> update = new HashMap<>();
                update.put(CORRECT, number(snapshot.get(CORRECT)) + correct);
                update.put(TOTAL, number(snapshot.get(TOTAL)) + total);
                update.put(WATERMARKS, Collections.singletonMap(installation, batch.lastKey()));
                transaction.set(doc, update, SetOptions.merge());
            }
            return null;
        }).addOnCompleteListener(result -> {
            if (selected != generation || !owner.equals(currentUid())) return;
            syncing = false;
            if (result.isSuccessful()) {
                // The confirmed snapshot removes this batch. Start again if another attempt arrived meanwhile.
                if (!pending(owner).tailMap(batch.lastKey(), false).isEmpty()) sync();
            } else {
                Log.w("ListeningStats", "Counter increments remain pending", result.getException());
                main.postDelayed(retry, 15_000);
            }
        });
    }

    private void publish() {
        if (observers.isEmpty()) return;
        long correct;
        long total;
        if (uid == null) {
            correct = guest.getInt(LEGACY_CORRECT, 0);
            total = guest.getInt(LEGACY_TOTAL, 0);
        } else {
            String key = prefix(uid);
            correct = accounts.getLong(key + CORRECT, 0L);
            total = accounts.getLong(key + TOTAL, 0L);
            for (long packed : pending(uid).values()) {
                correct += (int) (packed >>> 32);
                total += (int) packed;
            }
        }
        for (Observer observer : observers) observer.updated(correct, total);
    }

    private DocumentReference user(String owner) {
        return db.collection("users").document(owner);
    }

    private long appliedThrough(DocumentSnapshot snapshot) {
        return number(snapshot.get(FieldPath.of(WATERMARKS, installation)));
    }

    private static long number(Object value) {
        return value instanceof Number ? Math.max(0L, ((Number) value).longValue()) : 0L;
    }

    private TreeMap<Long, Long> pending(String owner) {
        String start = prefix(owner) + "pending:";
        TreeMap<Long, Long> result = new TreeMap<>();
        for (Map.Entry<String, ?> entry : accounts.getAll().entrySet()) {
            if (entry.getKey().startsWith(start)) {
                result.put(Long.parseLong(entry.getKey().substring(start.length())), (Long) entry.getValue());
            }
        }
        return result;
    }

    private static String prefix(String owner) {
        return owner.length() + ":" + owner + ":";
    }
}
