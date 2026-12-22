package com.example.finalproject.grammar;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;
import com.example.finalproject.model.Question;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;

public class Grammar_Question extends AppCompatActivity {

    TextView tvQuestion, tvAnswerA, tvAnswerB, tvAnswerC, tvAnswerD;
    TextView tvQuestionNumber, btnNext, btnPrevious, btnBack;
    LinearLayout optionA, optionB, optionC, optionD;
    RadioButton rbA, rbB, rbC, rbD;
    LinearLayout explanationBox;
    TextView tvResult, tvExplanation;

    FirebaseFirestore db;
    ArrayList<Question> listQuestions = new ArrayList<>();
    ArrayList<String> userAnswers = new ArrayList<>();

    // Dữ liệu được truyền sang từ màn hình kết quả khi xem lại
    ArrayList<String> reviewQuestions = new ArrayList<>();
    ArrayList<String> reviewOptionA = new ArrayList<>();
    ArrayList<String> reviewOptionB = new ArrayList<>();
    ArrayList<String> reviewOptionC = new ArrayList<>();
    ArrayList<String> reviewOptionD = new ArrayList<>();
    ArrayList<String> reviewCorrectAnswers = new ArrayList<>();
    ArrayList<String> reviewExplanations = new ArrayList<>();

    int currentIndex = 0;
    boolean answerSelected = false;
    boolean isReviewMode = false;
    boolean isFinishingQuiz = false;
    String lessonId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.grammar_activity_question);

        View mainView = findViewById(R.id.main);
        if (mainView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(mainView, (v, insets) -> {
                Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(systemBars.left, systemBars.top,
                        systemBars.right, systemBars.bottom);
                return insets;
            });
        }

        lessonId = getIntent().getStringExtra("lessonId");
        if (lessonId == null || lessonId.trim().isEmpty()) {
            Toast.makeText(this, "Không tìm thấy thông tin bài học!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        initViews();
        db = FirebaseFirestore.getInstance();
        isReviewMode = getIntent().getBooleanExtra("isReviewMode", false);
        setupNavigation();

        if (isReviewMode) {
            loadReviewData();
        } else {
            answer();
            questionFromDatabase();
        }
    }

    private int getQuestionCount() {
        return isReviewMode ? reviewQuestions.size() : listQuestions.size();
    }

    private int calculateScore() {
        int score = 0;
        for (int i = 0; i < listQuestions.size(); i++) {
            String userAnswer = userAnswers.get(i);
            String correctAnswer = listQuestions.get(i).getCorrectAnswer();
            if (userAnswer != null && correctAnswer != null
                    && userAnswer.equalsIgnoreCase(correctAnswer.trim())) {
                score++;
            }
        }
        return score;
    }

    private void checkAnswer(String selectedAnswer) {
        if (listQuestions.isEmpty() || currentIndex < 0
                || currentIndex >= listQuestions.size()) return;

        Question q = listQuestions.get(currentIndex);
        String correctAnswer = q.getCorrectAnswer() != null
                ? q.getCorrectAnswer().trim() : "";
        String explanation = q.getExplanation() != null
                ? q.getExplanation().trim() : "Không có giải thích chi tiết.";

        explanationBox.setVisibility(View.VISIBLE);
        if (selectedAnswer.equalsIgnoreCase(correctAnswer)) {
            tvResult.setText("✓ Chính xác!");
            tvResult.setTextColor(Color.parseColor("#2E7D32"));
        } else {
            tvResult.setText("✗ Chưa chính xác!");
            tvResult.setTextColor(Color.parseColor("#C62828"));
        }
        tvExplanation.setText("Đáp án đúng: " + correctAnswer + "\n\n" + explanation);
    }

    private void answer() {
        optionA.setOnClickListener(v -> selectAnswer("A"));
        optionB.setOnClickListener(v -> selectAnswer("B"));
        optionC.setOnClickListener(v -> selectAnswer("C"));
        optionD.setOnClickListener(v -> selectAnswer("D"));

        // Chỉ cho phép chọn đáp án bằng cách nhấn vào cả dòng
        rbA.setClickable(false);
        rbB.setClickable(false);
        rbC.setClickable(false);
        rbD.setClickable(false);
    }

    private void selectAnswer(String answer) {
        if (answerSelected || currentIndex >= userAnswers.size()) return;
        answerSelected = true;
        rbA.setChecked("A".equals(answer));
        rbB.setChecked("B".equals(answer));
        rbC.setChecked("C".equals(answer));
        rbD.setChecked("D".equals(answer));
        userAnswers.set(currentIndex, answer);
        checkAnswer(answer);
    }

    private void displayQuestion() {
        int total = getQuestionCount();
        if (total == 0 || currentIndex < 0 || currentIndex >= total) return;

        String questionText;
        String a, b, c, d, savedAnswer;
        String correctAnswer = "";
        String explanation = "Không có giải thích chi tiết.";

        if (isReviewMode) {
            questionText = reviewQuestions.get(currentIndex);
            a = reviewOptionA.get(currentIndex);
            b = reviewOptionB.get(currentIndex);
            c = reviewOptionC.get(currentIndex);
            d = reviewOptionD.get(currentIndex);
            savedAnswer = userAnswers.get(currentIndex);
            correctAnswer = reviewCorrectAnswers.get(currentIndex);
            explanation = reviewExplanations.get(currentIndex);
        } else {
            Question q = listQuestions.get(currentIndex);
            questionText = q.getQuestion();
            a = q.getOptionA();
            b = q.getOptionB();
            c = q.getOptionC();
            d = q.getOptionD();
            savedAnswer = userAnswers.get(currentIndex);
        }

        tvQuestion.setText(questionText != null ? questionText : "");
        tvAnswerA.setText(a != null ? a : "");
        tvAnswerB.setText(b != null ? b : "");
        tvAnswerC.setText(c != null ? c : "");
        tvAnswerD.setText(d != null ? d : "");

        // Bo tat ca cac lua chon cu truoc, sau do moi danh dau dap an da chon.
        // Cach nay tranh hien tuong dap an cu va dap an moi cung sang trong mot khung hinh.
        rbA.setChecked(false);
        rbB.setChecked(false);
        rbC.setChecked(false);
        rbD.setChecked(false);

        if ("A".equals(savedAnswer)) {
            rbA.setChecked(true);
        } else if ("B".equals(savedAnswer)) {
            rbB.setChecked(true);
        } else if ("C".equals(savedAnswer)) {
            rbC.setChecked(true);
        } else if ("D".equals(savedAnswer)) {
            rbD.setChecked(true);
        }

        // Cap nhat drawable ngay lap tuc, khong de hieu ung trang thai cu nhay mot nhip.
        rbA.jumpDrawablesToCurrentState();
        rbB.jumpDrawablesToCurrentState();
        rbC.jumpDrawablesToCurrentState();
        rbD.jumpDrawablesToCurrentState();

        answerSelected = savedAnswer != null && !savedAnswer.isEmpty();

        if (isReviewMode) {
            explanationBox.setVisibility(View.VISIBLE);
            if (savedAnswer == null || savedAnswer.isEmpty()) {
                tvResult.setText("Chưa trả lời!");
                tvResult.setTextColor(Color.GRAY);
            } else if (savedAnswer.equalsIgnoreCase(correctAnswer)) {
                tvResult.setText("✓ Chính xác!");
                tvResult.setTextColor(Color.parseColor("#2E7D32"));
            } else {
                tvResult.setText("✗ Chưa chính xác!");
                tvResult.setTextColor(Color.parseColor("#C62828"));
            }
            tvExplanation.setText("Đáp án bạn chọn: "
                    + ((savedAnswer == null || savedAnswer.isEmpty()) ? "Chưa trả lời" : savedAnswer)
                    + "\nĐáp án đúng: " + correctAnswer + "\n\n"
                    + ((explanation == null || explanation.isEmpty())
                    ? "Không có giải thích chi tiết." : explanation));
        } else if (savedAnswer == null || savedAnswer.isEmpty()) {
            explanationBox.setVisibility(View.GONE);
            tvResult.setText("");
            tvExplanation.setText("");
        } else {
            checkAnswer(savedAnswer);
        }

        tvQuestionNumber.setText("Câu hỏi " + (currentIndex + 1) + "/" + total);
        btnNext.setText(currentIndex == total - 1
                ? (isReviewMode ? "Kết thúc" : "Hoàn thành") : "Tiếp");
    }

    private void loadReviewData() {
        reviewQuestions = getIntent().getStringArrayListExtra("reviewQuestions");
        reviewOptionA = getIntent().getStringArrayListExtra("reviewOptionA");
        reviewOptionB = getIntent().getStringArrayListExtra("reviewOptionB");
        reviewOptionC = getIntent().getStringArrayListExtra("reviewOptionC");
        reviewOptionD = getIntent().getStringArrayListExtra("reviewOptionD");
        reviewCorrectAnswers = getIntent().getStringArrayListExtra("reviewCorrectAnswers");
        reviewExplanations = getIntent().getStringArrayListExtra("reviewExplanations");
        userAnswers = getIntent().getStringArrayListExtra("userAnswers");

        if (reviewQuestions == null || reviewOptionA == null || reviewOptionB == null
                || reviewOptionC == null || reviewOptionD == null
                || reviewCorrectAnswers == null || reviewExplanations == null
                || userAnswers == null) {
            Toast.makeText(this, "Không tìm thấy dữ liệu bài làm để xem lại!", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        int count = reviewQuestions.size();
        if (count == 0 || reviewOptionA.size() != count || reviewOptionB.size() != count
                || reviewOptionC.size() != count || reviewOptionD.size() != count
                || reviewCorrectAnswers.size() != count || reviewExplanations.size() != count
                || userAnswers.size() != count) {
            Toast.makeText(this, "Dữ liệu xem lại không đầy đủ!", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        currentIndex = 0;
        displayQuestion();
    }

    // kiểm tra các câu hỏi trước khi đưa vào danh sách luyện tập

    private boolean isValidQuestion(Question question) {
        if (question == null) {
            return false;
        }

        // Kiểm tra nội dung câu hỏi
        if (question.getQuestion() == null ||
                question.getQuestion().trim().isEmpty()) {
            return false;
        }

        // Kiểm tra 4 lựa chọn
        if (question.getOptionA() == null || question.getOptionA().trim().isEmpty() ||
                question.getOptionB() == null || question.getOptionB().trim().isEmpty() ||
                question.getOptionC() == null || question.getOptionC().trim().isEmpty() ||
                question.getOptionD() == null || question.getOptionD().trim().isEmpty()) {
            return false;
        }

        // Kiểm tra đáp án đúng phải là A, B, C hoặc D
        String correctAnswer = question.getCorrectAnswer();

        if (correctAnswer == null) {
            return false;
        }

        correctAnswer = correctAnswer.trim();

        return correctAnswer.equalsIgnoreCase("A") ||
                correctAnswer.equalsIgnoreCase("B") ||
                correctAnswer.equalsIgnoreCase("C") ||
                correctAnswer.equalsIgnoreCase("D");
    }


    private void questionFromDatabase() {
        db.collection("grammar_questions")
                .whereEqualTo("lessonId", lessonId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    listQuestions.clear();
                    for (DocumentSnapshot document : queryDocumentSnapshots) {
                        Question question = document.toObject(Question.class);

                        if (isValidQuestion(question)) {
                            listQuestions.add(question);
                        }
                    }
                    Collections.shuffle(listQuestions);
                    if (listQuestions.size() > 20) {
                        listQuestions = new ArrayList<>(listQuestions.subList(0, 20));
                    }
                    userAnswers.clear();
                    for (int i = 0; i < listQuestions.size(); i++) userAnswers.add("");

                    if (!listQuestions.isEmpty()) {
                        currentIndex = 0;
                        displayQuestion();
                    } else {
                        Toast.makeText(this, "Bài học này chưa có câu hỏi!", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi tải câu hỏi: " + e.getMessage(), Toast.LENGTH_LONG).show();
                    finish();
                });
    }

    private void setupNavigation() {
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());

        btnNext.setOnClickListener(v -> {
            int total = getQuestionCount();
            if (total == 0) return;
            if (currentIndex < total - 1) {
                currentIndex++;
                displayQuestion();
            } else if (isReviewMode) {
                finish();
            } else {
                finishQuiz();
            }
        });

        btnPrevious.setOnClickListener(v -> {
            if (currentIndex > 0) {
                currentIndex--;
                displayQuestion();
            }
        });
    }

    private void finishQuiz() {

        if (isFinishingQuiz) {
            return;
        }

        isFinishingQuiz = true;
        int total = listQuestions.size();
        int correct = calculateScore();
        int answered = 0;
        for (String answer : userAnswers) {
            if (answer != null && !answer.isEmpty()) answered++;
        }
        int wrong = answered - correct;
        int unanswered = total - answered;

        ArrayList<String> questions = new ArrayList<>();
        ArrayList<String> optionAList = new ArrayList<>();
        ArrayList<String> optionBList = new ArrayList<>();
        ArrayList<String> optionCList = new ArrayList<>();
        ArrayList<String> optionDList = new ArrayList<>();
        ArrayList<String> correctAnswers = new ArrayList<>();
        ArrayList<String> explanations = new ArrayList<>();

        for (Question q : listQuestions) {
            questions.add(q.getQuestion() != null ? q.getQuestion() : "");
            optionAList.add(q.getOptionA() != null ? q.getOptionA() : "");
            optionBList.add(q.getOptionB() != null ? q.getOptionB() : "");
            optionCList.add(q.getOptionC() != null ? q.getOptionC() : "");
            optionDList.add(q.getOptionD() != null ? q.getOptionD() : "");
            correctAnswers.add(q.getCorrectAnswer() != null ? q.getCorrectAnswer() : "");
            explanations.add(q.getExplanation() != null ? q.getExplanation() : "");
        }

        Intent intent = new Intent(Grammar_Question.this, Grammar_Result.class);
        intent.putExtra("correctCount", correct);
        intent.putExtra("wrongCount", wrong);
        intent.putExtra("unansweredCount", unanswered);
        intent.putExtra("totalCount", total);
        intent.putExtra("lessonId", lessonId);
        intent.putStringArrayListExtra("reviewQuestions", questions);
        intent.putStringArrayListExtra("reviewOptionA", optionAList);
        intent.putStringArrayListExtra("reviewOptionB", optionBList);
        intent.putStringArrayListExtra("reviewOptionC", optionCList);
        intent.putStringArrayListExtra("reviewOptionD", optionDList);
        intent.putStringArrayListExtra("reviewCorrectAnswers", correctAnswers);
        intent.putStringArrayListExtra("reviewExplanations", explanations);
        intent.putStringArrayListExtra("userAnswers", new ArrayList<>(userAnswers));
        startActivity(intent);
        finish();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvQuestion = findViewById(R.id.tvQuestion);
        tvAnswerA = findViewById(R.id.tvAnswerA);
        tvAnswerB = findViewById(R.id.tvAnswerB);
        tvAnswerC = findViewById(R.id.tvAnswerC);
        tvAnswerD = findViewById(R.id.tvAnswerD);
        tvQuestionNumber = findViewById(R.id.tvQuestionNumber);
        optionA = findViewById(R.id.optionA);
        optionB = findViewById(R.id.optionB);
        optionC = findViewById(R.id.optionC);
        optionD = findViewById(R.id.optionD);
        rbA = findViewById(R.id.rbA);
        rbB = findViewById(R.id.rbB);
        rbC = findViewById(R.id.rbC);
        rbD = findViewById(R.id.rbD);
        explanationBox = findViewById(R.id.explanationBox);
        tvResult = findViewById(R.id.tvResult);
        tvExplanation = findViewById(R.id.tvExplanation);
        btnNext = findViewById(R.id.btnNext);
        btnPrevious = findViewById(R.id.btnPrevious);
    }
}
