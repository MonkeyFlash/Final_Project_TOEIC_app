package com.example.finalproject.listening;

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

import com.example.finalproject.R;
import com.example.finalproject.ui.MainActivity;

import java.util.ArrayList;

/** Kết quả một lượt Practice; answer key vẫn nằm trong snapshot để màn này chỉ đọc/chấm tại chỗ. */
public class ListeningResult extends AppCompatActivity {
    private ListeningAttempt attempt;
    private String attemptId;
    private ArrayList<String> answers;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Nhận ID snapshot và answers từ ListeningLearn.submit(); Result chấm lượt hiện tại
        // để trình bày đúng/sai/trống, không cộng lại thống kê đã ghi trước khi mở màn này.
        attempt = ListeningAttempt.read(this, getIntent().getExtras());
        attemptId = getIntent().getStringExtra(ListeningAttempt.EXTRA_ID);
        answers = getIntent().getStringArrayListExtra("answers");
        if (attempt == null || !attempt.isValid() || answers == null
                || answers.size() != attempt.questionCount()) {
            Toast.makeText(this, getString(R.string.listening_restore_result_failed), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_listening_ybm_result);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        int[] score = attempt.score(answers);
        int total = attempt.questionCount();
        int percentage = total > 0 ? score[0] * 100 / total : 0;

        TextView title = findViewById(R.id.listeningResultTitle);
        title.setText(attempt.multiPart()
                ? getString(R.string.listening_result_title_mixed)
                : getString(R.string.listening_result_title_part, attempt.part));

        ((ProgressBar) findViewById(R.id.listeningResultProgress)).setProgress(percentage);
        ((TextView) findViewById(R.id.listeningResultScore)).setText(
                getString(R.string.listening_correct_total, score[0], total));
        ((TextView) findViewById(R.id.listeningResultPercentage)).setText(
                getString(R.string.listening_accuracy_value, percentage));
        ((TextView) findViewById(R.id.listeningResultEncouragement)).setText(
                percentage >= 80 ? R.string.listening_result_encouragement_high
                        : percentage >= 50 ? R.string.listening_result_encouragement_mid
                        : R.string.listening_result_encouragement_low);
        ((TextView) findViewById(R.id.listeningResultCorrect)).setText(
                getString(R.string.listening_result_correct_count, score[0]));
        ((TextView) findViewById(R.id.listeningResultWrong)).setText(
                getString(R.string.listening_result_wrong_count, score[1]));
        ((TextView) findViewById(R.id.listeningResultUnanswered)).setText(
                getString(R.string.listening_result_unanswered_count, score[2]));

        findViewById(R.id.btnBack).setOnClickListener(view -> finish());
        findViewById(R.id.reviewListeningResult).setOnClickListener(view -> review());
        findViewById(R.id.listeningResultHome).setOnClickListener(view -> {
            Intent home = new Intent(this, MainActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(home);
            finish();
        });
    }

    private void review() {
        // Nút Xem lại mở cùng ListeningLearn, truyền review=true, index=0, answers và ID
        // snapshot; Learn khóa chọn đáp án nhưng cho replay. Home về MainActivity, Back đóng Result.
        Intent intent = new Intent(this, ListeningLearn.class)
                .putExtra("review", true)
                .putExtra("index", 0)
                .putStringArrayListExtra("answers", answers);
        if (attemptId != null) intent.putExtra(ListeningAttempt.EXTRA_ID, attemptId);
        else intent.putExtra("session", attempt.unitAt(0));
        startActivity(intent);
    }

    @Override protected void onDestroy() {
        if (isFinishing()) ListeningAttempt.discard(this, attemptId);
        super.onDestroy();
    }
}
