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
import android.content.SharedPreferences;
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
            showTimers();
            updateStatus();
        }
    }

    private void showTimers() {
        tvListeningTimer.setText(formatTime(ListeningTimer.getTimeLeft(this, testId)));
        tvReadingTimer.setText(formatTime(ReadingTimer.getTimeLeft(this, testId)));
        handler.postDelayed(updateTimers, 1000);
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
    private void checkAttempt(int part) {

        if (isLoading) return;

        if (getPartActivity(part) == null) {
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

        db.collection("users")
                .document(uid)
                .collection("mock_test_results")
                .whereEqualTo("testId", testId)
                .whereEqualTo("status", "in_progress")
                .limit(1)
                .get(com.google.firebase.firestore.Source.SERVER)
                .addOnSuccessListener(snapshot -> {

                    if (!snapshot.isEmpty()) {

                        DocumentSnapshot doc = snapshot.getDocuments().get(0);

                        attemptId = doc.getId();

                        // Kiểm tra Part đã nộp chưa
                        if (doc.getLong("part" + part) != null) {

                            isLoading = false;

                            Toast.makeText(this,
                                    "Bạn đã hoàn thành Part " + part + "!",
                                    Toast.LENGTH_SHORT).show();

                            return;
                        }

                        openPart(part);

                    } else {
                            // tạo lượt thi mưới
                        createAttempt(uid, part);
                    }
                })
                .addOnFailureListener(e -> {

                    isLoading = false;

                    Toast.makeText(this, e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
    private void createAttempt(String uid, int part) {

        Map<String, Object> data = new HashMap<>();

        data.put("testId", testId);
        data.put("status", "in_progress");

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

                    attemptId = documentReference.getId();

                    openPart(part);
                })
                .addOnFailureListener(e -> {

                    isLoading = false;

                    Toast.makeText(this, e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
    private void openPart(int part) {
        Class<?> activity = getPartActivity(part);

        if (activity == null || isFinishing() || isDestroyed()) {
            isLoading = false;
            return;
        }

        // Part 1 đến 4: Listening
        if (part <= 4) {

            ListeningTimer.startTimer(this, testId);
            long sectionEndMs = ListeningTimer.getEndTime(this, testId);
            db.collection("users").document(FirebaseAuth.getInstance().getUid())
                    .collection("mock_test_results").document(attemptId)
                    .update("listeningEndMs", sectionEndMs)
                    .addOnSuccessListener(unused -> launchPart(activity, part, sectionEndMs))
                    .addOnFailureListener(error -> {
                        isLoading = false;
                        Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
                    });
            return;

        } else {

            // Part 5 đến 7: Reading
            ReadingTimer.startTimer(this, testId);
        }

        launchPart(activity, part, 0);
    }

    private void launchPart(Class<?> activity, int part, long sectionEndMs) {
        isLoading = false;
        if (isFinishing() || isDestroyed()) return;
        Intent intent = new Intent(this, activity);

        intent.putExtra("testId", testId);
        intent.putExtra("attemptId", attemptId);
        intent.putExtra("part", part);
        if (part <= 4) intent.putExtra("sectionEndMs", sectionEndMs);

        startActivity(intent);
    }
    private void updateStatus() {

        FirebaseUser user = FirebaseAuth.getInstance()
                .getCurrentUser();

        if (user == null) return;

        String uid = user.getUid();

        db.collection("users")
                .document(uid)
                .collection("mock_test_results")
                .whereEqualTo("testId", testId)
                .whereEqualTo("status", "in_progress")
                .limit(1)
                .get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {

                    DocumentSnapshot doc = null;

                    if (!snapshot.isEmpty()) {
                        doc = snapshot.getDocuments().get(0);
                    }

                    showPartStatus(doc, "part1", 6, tvStatusPart1);
                    showPartStatus(doc, "part2", 25, tvStatusPart2);
                    showPartStatus(doc, "part3", 39, tvStatusPart3);
                    showPartStatus(doc, "part4", 30, tvStatusPart4);
                    showPartStatus(doc, "part5", 30, tvStatusPart5);
                    showPartStatus(doc, "part6", 16, tvStatusPart6);
                    showPartStatus(doc, "part7", 54, tvStatusPart7);

                })
                .addOnFailureListener(e -> {

                    Toast.makeText(this, "Lỗi tải kết quả: "
                            + e.getMessage(), Toast.LENGTH_SHORT).show();

                });
    }

    private void showPartStatus(DocumentSnapshot doc,
                                String part, int total,
                                TextView tvStatus) {

        Long correct = null;

        if (doc != null) {
            correct = doc.getLong(part);
        }

        if (correct != null) {

            tvStatus.setText("✓ " + correct + "/" + total);
            tvStatus.setTextColor(Color.parseColor("#16A34A"));
            tvStatus.setTextSize(16);

        } else {

            tvStatus.setText("Chưa làm");
            tvStatus.setTextColor(Color.parseColor("#757575"));
            tvStatus.setTextSize(13);
        }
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
        tvStatusPart1 = findViewById(R.id.tvStatusPart1);
        tvStatusPart2 = findViewById(R.id.tvStatusPart2);
        tvStatusPart3 = findViewById(R.id.tvStatusPart3);
        tvStatusPart4 = findViewById(R.id.tvStatusPart4);
        tvStatusPart5 = findViewById(R.id.tvStatusPart5);
        tvStatusPart6 = findViewById(R.id.tvStatusPart6);
        tvStatusPart7 = findViewById(R.id.tvStatusPart7);


    }


}
