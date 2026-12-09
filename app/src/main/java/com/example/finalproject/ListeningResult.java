package com.example.finalproject;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.finalproject.listening.ListeningAttempt;
import java.util.ArrayList;

public class ListeningResult extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_part5_result);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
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
                    .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP)); finish();
        });
    }
}
