package com.example.finalproject.test;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

import java.util.Locale;
import androidx.appcompat.app.AlertDialog;
import com.google.firebase.firestore.Query;
import android.graphics.Color;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;

import android.widget.Toast;

import java.util.HashMap;
import java.util.Map;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.Source;

public class TestPart extends AppCompatActivity {
    private TextView tvListeningTimer, tvReadingTimer;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable updateTimers = this::showTimers;
    LinearLayout itemPart1,itemPart2,itemPart3,itemPart4,itemPart5,itemPart6,itemPart7;
    TextView tvStatusPart1,tvStatusPart2,tvStatusPart3,tvStatusPart4,tvStatusPart5,tvStatusPart6,tvStatusPart7;
    int testId;

    FirebaseFirestore db = FirebaseFirestore.getInstance();

    private SectionClock clock = new SectionClock(0, 0);
    private TextView sectionHint;
    private TextView tvFlaggedQuestions;
    private LinearLayout[] partViews;
    private int statusVersion;
    String attemptId;
    boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_test_part);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        if (findViewById(R.id.btnBack) != null) {
            findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        }
        testId = getIntent().getIntExtra("testId", -1);
        if (testId <= 0) {
            finish();
            return;
        }
        initViews();
        goTest();
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (testId > 0) {
            String uid = FirebaseAuth.getInstance().getUid();
            if (uid != null && attemptId != null) {
                showFlags(new ReadingDraft(this, uid, attemptId));
            }
            showTimers();
            updateStatus();
        }
    }

    private void showTimers() {
        renderSections();
        handler.postDelayed(updateTimers, 1000);
    }

    private void renderSections() {
        // Part 1–4 cùng dùng deadline Listening; Part 5–7 dùng Reading. Hai đồng hồ độc lập,
        // nhưng khi một section đang chạy thì section còn lại bị khóa.
        long now = System.currentTimeMillis();
        tvListeningTimer.setText(formatTime(clock.remaining(1, now)));
        tvReadingTimer.setText(formatTime(clock.remaining(5, now)));
        for (int i = 0; i < partViews.length; i++) {
            partViews[i].setAlpha(clock.locked(i + 1, now) ? 0.45f : 1f);
        }
        String hint;
        if (clock.listeningEnd > now) hint = "Đang làm Listening · Reading bị khóa";
        else if (clock.readingEnd > now) hint = "Đang làm Reading · Listening bị khóa";
        else if (clock.expired(1, now) && clock.expired(5, now)) hint = "Hết giờ · Hãy nộp bài";
        else if (clock.expired(5, now)) hint = "Reading đã kết thúc";
        else if (clock.expired(1, now)) hint = "Listening đã kết thúc";
        else hint = "Chọn Part để bắt đầu";
        if (!hint.contentEquals(sectionHint.getText())) sectionHint.setText(hint);
    }

    private static SectionClock clockFrom(DocumentSnapshot doc) {
        Long listening = doc == null ? null : doc.getLong("listeningEndMs");
        Long reading = doc == null ? null : doc.getLong("readingEndMs");
        return new SectionClock(listening == null ? 0 : listening, reading == null ? 0 : reading);
    }

    private static void putClock(Map<String, Object> fields, SectionClock value) {
        fields.put("listeningEndMs", value.listeningEnd);
        fields.put("readingEndMs", value.readingEnd);
    }

    private String formatTime(long millis) {
        long seconds = (millis + 999) / 1000;
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    protected void onStop() {
        handler.removeCallbacks(updateTimers);
        super.onStop();
    }

    private void goTest() {

        findViewById(R.id.btnSubmit).setOnClickListener(v -> confirmSubmission());
        itemPart1.setOnClickListener(v -> checkAttempt(1));
        itemPart2.setOnClickListener(v -> checkAttempt(2));
        itemPart3.setOnClickListener(v -> checkAttempt(3));
        itemPart4.setOnClickListener(v -> checkAttempt(4));
        itemPart5.setOnClickListener(v -> checkAttempt(5));
        itemPart6.setOnClickListener(v -> checkAttempt(6));
        itemPart7.setOnClickListener(v -> checkAttempt(7));

    }
    private Class<?> getPartActivity(int part) {
        return PartActivityRouter.activityFor(part);
    }

    private Query pendingAttempt(String uid) {
        return db.collection("users").document(uid)
                .collection("mock_test_results")
                .whereEqualTo("testId", testId)
                .whereEqualTo("status", "in_progress")
                .limit(1);
    }

    private void checkAttempt(int part) {

        // Entry cho cả bảy Part: router chọn Activity, clock chặn Part hết hạn hoặc section
        // kia còn chạy; Listening Part 1–4 sau đó nhận cùng attemptId và deadline của nhóm.

        if (isLoading) return;

        long now = System.currentTimeMillis();
        if (clock.expired(part, now)) {
            Toast.makeText(this, "Phần thi này đã kết thúc.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (getPartActivity(part) == null) {
            if (clock.otherRunning(part, now)) {
                String active = SectionClock.isListening(part) ? "Reading" : "Listening";
                Toast.makeText(this, "Bạn đang làm " + active + ". Phần còn lại đang khóa.",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Toast.makeText(this, "Part này chưa hoàn thiện",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        FirebaseUser user = FirebaseAuth.getInstance()
                .getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Vui lòng đăng nhập",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        isLoading = true;

        String uid = user.getUid();

        pendingAttempt(uid).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {

                    if (!snapshot.isEmpty()) {

                        if (isFinishing() || isDestroyed()) return;
                        DocumentSnapshot doc = snapshot.getDocuments().get(0);
                        clock = clockFrom(doc);
                        renderSections();
                        long time = System.currentTimeMillis();
                        if (clock.expired(part, time)) {
                            entryFailed("Phần thi này đã kết thúc.");
                        } else if (clock.otherRunning(part, time)) {
                            isLoading = false;
                            String active = SectionClock.isListening(part) ? "Reading" : "Listening";
                            new AlertDialog.Builder(this)
                                    .setTitle("Kết thúc " + active + "?")
                                    .setMessage("Sau khi chuyển phần, bạn không thể quay lại sửa "
                                            + active + ". Đáp án được giữ đến khi nộp bài chung.")
                                    .setNegativeButton("Ở lại", null)
                                    .setPositiveButton("Kết thúc và chuyển", (dialog, which) ->
                                            enterSection(doc, part, uid, true))
                                    .show();
                        } else {
                            enterSection(doc, part, uid, false);
                        }
                    } else {
                        createAttempt(uid, part);
                    }
                })
                .addOnFailureListener(e -> {

                    isLoading = false;

                    Toast.makeText(this, e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
    private void entryFailed(String message) {
        isLoading = false;
        if (isFinishing() || isDestroyed()) return;
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        updateStatus();
    }

    private void enterSection(DocumentSnapshot doc, int part, String uid, boolean finishOther) {
        // Hub đọc attempt đang làm rồi chốt đồng hồ trong transaction trước khi mở Activity.
        // Callback thành công trả clock mới về đây; nếu đổi Reading↔Listening thì section cũ
        // dừng, section mới nhận deadline riêng nhưng vẫn dùng cùng attemptId và bộ đáp án.
        isLoading = true;
        db.runTransaction(tx -> {
            DocumentSnapshot latest = tx.get(doc.getReference());
            if (!"in_progress".equals(latest.getString("status"))) {
                throw new IllegalStateException("Lượt thi đã kết thúc.");
            }
            SectionClock before = clockFrom(latest);
            SectionClock after = before.enter(part, System.currentTimeMillis(), finishOther);
            if (before != after) {
                Map<String, Object> changes = new HashMap<>();
                putClock(changes, after);
                tx.update(doc.getReference(), changes);
            }
            return after;
        }).addOnSuccessListener(updated -> {
            if (isFinishing() || isDestroyed()) return;
            clock = updated;
            attemptId = doc.getId();
            Bundle draft = new Bundle();
            new ReadingDraft(this, uid, attemptId).choices(doc, part).forEach(draft::putString);
            openPart(part, draft);
        }).addOnFailureListener(e -> entryFailed(e.getMessage()));
    }

    private void createAttempt(String uid, int part) {

        // Lượt thi chung bắt đầu khi vào Part đầu tiên; nếu là Part 1–4 thì clock mở hạn
        // Listening 45 phút, còn nội dung đáp án được giữ local cho đến lúc nộp chung.

        Map<String, Object> data = new HashMap<>();

        data.put("testId", testId);
        data.put("status", "in_progress");
        SectionClock initial = new SectionClock(0, 0).enter(part, System.currentTimeMillis(), false);
        putClock(data, initial);

        for (int i = 1; i <= 7; i++) {
            data.put("part" + i, null);
        }

        data.put("listeningScore", null);
        data.put("readingScore", null);
        data.put("totalScore", null);

        data.put("startedAt", FieldValue.serverTimestamp());
        data.put("submittedAt", null);

        db.collection("users")
                .document(uid)
                .collection("mock_test_results")
                .add(data)
                .addOnSuccessListener(documentReference -> {

                    clock = initial;
                    attemptId = documentReference.getId();

                    openPart(part, new Bundle());
                })
                .addOnFailureListener(e -> {

                    isLoading = false;

                    Toast.makeText(this, e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
    private void openPart(int part, Bundle draft) {

        isLoading = false;

        Class<?> activity = getPartActivity(part);

        if (activity == null || isFinishing() || isDestroyed()) {
            return;
        }

        statusVersion++;
        if (clock.locked(part, System.currentTimeMillis())) {
            entryFailed("Phần thi đang khóa hoặc đã hết giờ.");
            return;
        }

        Intent intent = new Intent(this, activity);

        intent.putExtra("testId", testId);
        intent.putExtra("attemptId", attemptId);
        intent.putExtra("part", part);
        // Đây là hợp đồng hub→Part: test/attempt/part định danh đề và lượt, deadline giúp
        // Activity tự chặn thao tác khi hub ở nền, draft mang lựa chọn remote đã đọc để gộp
        // với bản local mới hơn. Part kết thúc thì finish() quay lại chính hub/attempt này.
        intent.putExtra("sectionEndMs", clock.deadline(part));
        intent.putExtra("draft", draft);

        startActivity(intent);
    }
    private void updateStatus() {

        FirebaseUser user = FirebaseAuth.getInstance()
                .getCurrentUser();

        if (user == null) return;

        String uid = user.getUid();

        int version = ++statusVersion;
        pendingAttempt(uid).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {

                    if (version != statusVersion || isDestroyed() || isFinishing()) return;
                    DocumentSnapshot doc = null;

                    if (!snapshot.isEmpty()) {
                        doc = snapshot.getDocuments().get(0);
                    }

                    clock = clockFrom(doc);
                    renderSections();
                    ReadingDraft local = doc == null ? null : new ReadingDraft(this, uid, doc.getId());
                    showFlags(local);
                    showPartStatus(doc, local, 1, tvStatusPart1);
                    showPartStatus(doc, local, 2, tvStatusPart2);
                    showPartStatus(doc, local, 3, tvStatusPart3);
                    showPartStatus(doc, local, 4, tvStatusPart4);
                    showPartStatus(doc, local, 5, tvStatusPart5);
                    showPartStatus(doc, local, 6, tvStatusPart6);
                    showPartStatus(doc, local, 7, tvStatusPart7);

                })
                .addOnFailureListener(e -> {

                    Toast.makeText(this, "Lỗi tải kết quả: "
                            + e.getMessage(), Toast.LENGTH_SHORT).show();

                });
    }

    private void showFlags(ReadingDraft local) {
        String flags = local == null ? "" : local.flaggedQuestions();
        tvFlaggedQuestions.setText(flags.isEmpty() ? getString(R.string.no_flags)
                : getString(R.string.flagged_questions, flags));
        tvFlaggedQuestions.setCompoundDrawablesRelativeWithIntrinsicBounds(
                flags.isEmpty() ? R.drawable.ic_question_flag : R.drawable.ic_question_flagged, 0, 0, 0);
    }

    private void showPartStatus(DocumentSnapshot doc, ReadingDraft local, int part, TextView status) {
        int count = local == null ? 0 : local.choices(doc, part).size();
        // Lượt cũ chỉ lưu điểm, không có đáp án để khôi phục.
        if (count == 0 && doc != null && doc.get("part" + part) != null) {
            count = AttemptProgress.total(part);
        }
        status.setText(AttemptProgress.status(part, count));
        status.setTextColor(Color.parseColor(count == 0 ? "#757575"
                : count >= AttemptProgress.total(part) ? "#15803D" : "#B45309"));
    }

    private void confirmSubmission() {
        // Nộp một lần cho cả bảy Part; MockSubmission gộp đáp án Listening 1–4 và Reading 5–7.
        if (isLoading) return;
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            Toast.makeText(this, "Vui lòng đăng nhập", Toast.LENGTH_SHORT).show();
            return;
        }
        isLoading = true;
        pendingAttempt(uid).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    isLoading = false;
                    if (isDestroyed() || isFinishing()) return;
                    if (snapshot.isEmpty()) {
                        Toast.makeText(this, "Bạn chưa bắt đầu lượt thi", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    DocumentSnapshot doc = snapshot.getDocuments().get(0);
                    ReadingDraft local = new ReadingDraft(this, uid, doc.getId());
                    MockSubmission submission = new MockSubmission(doc, testId, local);
                    new AlertDialog.Builder(this)
                            .setTitle("Nộp bài chung?")
                            .setMessage(submission.summary())
                            .setNegativeButton("Tiếp tục làm", null)
                            .setPositiveButton("Nộp bài", (dialog, which) -> submitAttempt(submission, local))
                            .show();
                })
                .addOnFailureListener(this::submissionFailed);
    }

    private void submitAttempt(MockSubmission submission, ReadingDraft local) {
        if (isLoading) return;
        isLoading = true;
        TextView button = findViewById(R.id.btnSubmit);
        button.setEnabled(false);
        button.setText("Đang chấm bài…");
        // Chỉ khi chấm Firestore thành công mới xóa bản nháp, reset cả hai đồng hồ và hiện
        // một kết quả chung; lỗi giữ lại draft để người học thử nộp lại.
        submission.submit().addOnSuccessListener(message -> {
            local.clear();
            ReadingTimer.resetTimer(getApplicationContext(), testId);
            ListeningTimer.resetTimer(getApplicationContext(), testId);
            if (isFinishing() || isDestroyed()) return;
            new AlertDialog.Builder(this)
                    .setTitle("Kết quả bài làm")
                    .setMessage(message)
                    .setPositiveButton("Xong", (dialog, which) -> finish())
                    .setCancelable(false)
                    .show();
        }).addOnFailureListener(this::submissionFailed);
    }

    private void submissionFailed(Exception error) {
        isLoading = false;
        if (isFinishing() || isDestroyed()) return;
        TextView button = findViewById(R.id.btnSubmit);
        button.setEnabled(true);
        button.setText("Nộp bài");
        Toast.makeText(this, "Chưa nộp được bài: " + error.getMessage(), Toast.LENGTH_LONG).show();
        updateStatus();
    }

    private void initViews() {
        tvListeningTimer = findViewById(R.id.tvListeningTimer);
        tvReadingTimer = findViewById(R.id.tvReadingTimer);
        itemPart1 = findViewById(R.id.itemPart1);
        itemPart2 = findViewById(R.id.itemPart2);
        itemPart3 = findViewById(R.id.itemPart3);
        itemPart4 = findViewById(R.id.itemPart4);
        itemPart5 = findViewById(R.id.itemPart5);
        itemPart6 = findViewById(R.id.itemPart6);
        itemPart7 = findViewById(R.id.itemPart7);
        sectionHint = findViewById(R.id.tvSectionHint);
        tvFlaggedQuestions = findViewById(R.id.tvFlaggedQuestions);
        partViews = new LinearLayout[]{itemPart1, itemPart2, itemPart3, itemPart4,
                itemPart5, itemPart6, itemPart7};
        tvStatusPart1 = findViewById(R.id.tvStatusPart1);
        tvStatusPart2 = findViewById(R.id.tvStatusPart2);
        tvStatusPart3 = findViewById(R.id.tvStatusPart3);
        tvStatusPart4 = findViewById(R.id.tvStatusPart4);
        tvStatusPart5 = findViewById(R.id.tvStatusPart5);
        tvStatusPart6 = findViewById(R.id.tvStatusPart6);
        tvStatusPart7 = findViewById(R.id.tvStatusPart7);


    }


}
