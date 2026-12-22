package com.example.finalproject.grammar;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.finalproject.R;

import java.util.ArrayList;

public class Grammar_Result extends AppCompatActivity {

    TextView tvScore, tvPercentage, tvEncouragement;
    TextView tvCorrect, tvWrong, tvUnanswered;
    TextView btnBack, btnReview, btnHome;
    ProgressBar progressCircle;

    int correct, wrong, unanswered, total;
    String lessonId;

    ArrayList<String> reviewQuestions;
    ArrayList<String> reviewOptionA;
    ArrayList<String> reviewOptionB;
    ArrayList<String> reviewOptionC;
    ArrayList<String> reviewOptionD;
    ArrayList<String> reviewCorrectAnswers;
    ArrayList<String> reviewExplanations;
    ArrayList<String> userAnswers;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.grammar_activity_result);
        initViews();

        Intent intent = getIntent();
        correct = intent.getIntExtra("correctCount", 0);
        wrong = intent.getIntExtra("wrongCount", 0);
        unanswered = intent.getIntExtra("unansweredCount", 0);
        total = intent.getIntExtra("totalCount", 0);
        lessonId = intent.getStringExtra("lessonId");

        reviewQuestions = intent.getStringArrayListExtra("reviewQuestions");
        reviewOptionA = intent.getStringArrayListExtra("reviewOptionA");
        reviewOptionB = intent.getStringArrayListExtra("reviewOptionB");
        reviewOptionC = intent.getStringArrayListExtra("reviewOptionC");
        reviewOptionD = intent.getStringArrayListExtra("reviewOptionD");
        reviewCorrectAnswers = intent.getStringArrayListExtra("reviewCorrectAnswers");
        reviewExplanations = intent.getStringArrayListExtra("reviewExplanations");
        userAnswers = intent.getStringArrayListExtra("userAnswers");

        displayResult();
        setupButtons();
    }

    private void displayResult() {
        int percentage = total > 0 ? Math.round((correct * 100f) / total) : 0;
        tvScore.setText(correct + "/" + total);
        tvPercentage.setText(percentage + "%");
        progressCircle.setMax(100);
        progressCircle.setProgress(percentage);
        tvCorrect.setText("Số câu đúng: " + correct);
        tvWrong.setText("Số câu sai: " + wrong);
        tvUnanswered.setText("Chưa trả lời: " + unanswered);

        if (percentage >= 90) {
            tvEncouragement.setText("Excellent! Bạn làm rất tốt! 🎉");
        } else if (percentage >= 70) {
            tvEncouragement.setText("Great job! Hãy tiếp tục phát huy nhé!");
        } else if (percentage >= 50) {
            tvEncouragement.setText("Good effort! Bạn đang tiến bộ!");
        } else {
            tvEncouragement.setText("Đừng bỏ cuộc! Hãy luyện tập thêm nhé!");
        }
    }

    private void setupButtons() {
        btnBack.setOnClickListener(v -> finish());

        btnReview.setOnClickListener(v -> {
            if (reviewQuestions == null || reviewQuestions.isEmpty()
                    || userAnswers == null) {
                return;
            }

            Intent intent = new Intent(Grammar_Result.this, Grammar_Question.class);
            intent.putExtra("lessonId", lessonId);
            intent.putExtra("isReviewMode", true);
            intent.putStringArrayListExtra("reviewQuestions", reviewQuestions);
            intent.putStringArrayListExtra("reviewOptionA", reviewOptionA);
            intent.putStringArrayListExtra("reviewOptionB", reviewOptionB);
            intent.putStringArrayListExtra("reviewOptionC", reviewOptionC);
            intent.putStringArrayListExtra("reviewOptionD", reviewOptionD);
            intent.putStringArrayListExtra("reviewCorrectAnswers", reviewCorrectAnswers);
            intent.putStringArrayListExtra("reviewExplanations", reviewExplanations);
            intent.putStringArrayListExtra("userAnswers", userAnswers);
            startActivity(intent);
        });

        btnHome.setOnClickListener(v -> finish());
    }

    private void initViews() {
        progressCircle = findViewById(R.id.progressCircle);
        tvScore = findViewById(R.id.tvScore);
        tvPercentage = findViewById(R.id.tvPercentage);
        tvEncouragement = findViewById(R.id.tvEncouragement);
        tvCorrect = findViewById(R.id.tvCorrect);
        tvWrong = findViewById(R.id.tvWrong);
        tvUnanswered = findViewById(R.id.tvUnanswered);
        btnBack = findViewById(R.id.btnBack);
        btnReview = findViewById(R.id.btnReview);
        btnHome = findViewById(R.id.btnHome);
    }
}
