package com.example.finalproject.listening;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;
import com.example.finalproject.ui.MainActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class ListeningResult extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_part5_result);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ListeningAttempt session = ListeningAttempt.read(this, getIntent().getExtras());
        String attemptId = getIntent().getStringExtra(ListeningAttempt.EXTRA_ID);
        ArrayList<String> answers = getIntent().getStringArrayListExtra("answers");
        if (session == null || !session.isValid() || answers == null || answers.size() != session.questionCount()) {
            Toast.makeText(this, "Không khôi phục được kết quả lượt luyện.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        ((TextView) findViewById(R.id.tvResultTitle)).setText(getString(R.string.listening_result_title, session.part));
        int[] score = session.score(answers);
        int total = session.questionCount(), percentage = score[0] * 100 / total;

        // Lưu kết quả luyện nghe vào SharedPreferences và Firestore
        saveListeningProgress(score[0], total);

        ((TextView) findViewById(R.id.tvScore)).setText(score[0] + "/" + total);
        ((TextView) findViewById(R.id.tvPercentage)).setText(percentage + "%");
        ((ProgressBar) findViewById(R.id.progressCircle)).setProgress(percentage);
        ((TextView) findViewById(R.id.tvCorrect)).setText("Số câu đúng: " + score[0]);
        ((TextView) findViewById(R.id.tvWrong)).setText("Số câu sai: " + score[1]);
        ((TextView) findViewById(R.id.tvUnanswered)).setText("Chưa trả lời: " + score[2]);
        ((TextView) findViewById(R.id.tvEncouragement)).setText(percentage >= 80
                ? "Làm tốt lắm! Tiếp tục luyện nghe nhé." : "Hãy nghe lại và xem các câu cần cải thiện.");
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnReview).setOnClickListener(v -> {
            Intent review = new Intent(this, ListeningLearn.class).putExtra("review", true)
                    .putStringArrayListExtra("answers", answers);
            if (attemptId != null) review.putExtra(ListeningAttempt.EXTRA_ID, attemptId);
            else review.putExtra("session", session.unitAt(0));
            startActivity(review);
        });
        findViewById(R.id.btnHome).setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP));
            finish();
        });
    }

    private void saveListeningProgress(int correct, int total) {
        SharedPreferences pref = getSharedPreferences("ListeningStats", MODE_PRIVATE);
        int oldTotal = pref.getInt("total_questions", 0);
        int oldCorrect = pref.getInt("total_correct", 0);

        SharedPreferences.Editor editor = pref.edit();
        editor.putInt("total_questions", oldTotal + total);
        editor.putInt("total_correct", oldCorrect + correct);
        editor.apply();

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            String uid = currentUser.getUid();
            FirebaseFirestore db = FirebaseFirestore.getInstance();

            Map<String, Object> data = new HashMap<>();
            data.put("listening_total_questions", FieldValue.increment(total));
            data.put("listening_correct_questions", FieldValue.increment(correct));

            db.collection("users").document(uid).set(data, SetOptions.merge());
        }
    }
}
