package com.example.finalproject.test;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.RadioButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;
import com.example.finalproject.model.Question;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.QuerySnapshot;

public class TestPart7 extends AppCompatActivity {
    private CountDownTimer countdown;
    private AlertDialog submitDialog;
    private int testId, currentIndex;
    private String attemptId;
    private boolean submitted;
    private TextView tvQuestion, tvQuestionNumber, btnNext, btnPrevious;
    private TextView tvAnswerA, tvAnswerB, tvAnswerC, tvAnswerD;
    private RadioButton rbA, rbB, rbC, rbD;

    private final ArrayList<Question> listQuestions = new ArrayList<>();
    private final ArrayList<String> questionIds = new ArrayList<>();
    private TextView tvPassage;

    private final ArrayList<String> passageForQuestion = new ArrayList<>();
    // Lưu lựa chọn theo ID câu hỏi, kể cả khi xoay màn hình.
    private Bundle userAnswers = new Bundle();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_test_part7);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        testId = getIntent().getIntExtra("testId", -1);
        attemptId = getIntent().getStringExtra("attemptId");

        if (testId <= 0 || attemptId == null || attemptId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy lượt thi",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        if (savedInstanceState != null && savedInstanceState.containsKey("answers")) {
            userAnswers = savedInstanceState.getBundle("answers");
            currentIndex = savedInstanceState.getInt("index");
        }

        initViews();
        setupNavigation();
        answer();
        questionFromDatabase();
    }

    private void initViews() {
        tvPassage = findViewById(R.id.tvPassage);
        tvQuestion = findViewById(R.id.tvQuestion);
        tvQuestionNumber = findViewById(R.id.tvQuestionNumber);
        tvAnswerA = findViewById(R.id.tvAnswerA);
        tvAnswerB = findViewById(R.id.tvAnswerB);
        tvAnswerC = findViewById(R.id.tvAnswerC);
        tvAnswerD = findViewById(R.id.tvAnswerD);
        rbA = findViewById(R.id.rbA);
        rbB = findViewById(R.id.rbB);
        rbC = findViewById(R.id.rbC);
        rbD = findViewById(R.id.rbD);
        btnNext = findViewById(R.id.btnNext);
        btnPrevious = findViewById(R.id.btnPrevious);
        findViewById(R.id.explanationBox).setVisibility(View.GONE);
    }

    private void setupNavigation() {
        findViewById(R.id.btnBack).setOnClickListener(v -> showSubmitDialog());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                showSubmitDialog();
            }
        });

        btnPrevious.setOnClickListener(v -> {
            if (currentIndex > 0) {
                currentIndex--;
                displayQuestion();
            }
        });

        btnNext.setOnClickListener(v -> {
            if (listQuestions.isEmpty()) {
                questionFromDatabase();
            } else if (currentIndex < listQuestions.size() - 1) {
                currentIndex++;
                displayQuestion();
            } else {
                showSubmitDialog();
            }
        });
    }

    private void answer() {
        findViewById(R.id.optionA).setOnClickListener(v -> selectAnswer("A"));
        findViewById(R.id.optionB).setOnClickListener(v -> selectAnswer("B"));
        findViewById(R.id.optionC).setOnClickListener(v -> selectAnswer("C"));
        findViewById(R.id.optionD).setOnClickListener(v -> selectAnswer("D"));
    }

    private void selectAnswer(String choice) {
        if (submitted || listQuestions.isEmpty() || ReadingTimer.getTimeLeft(this, testId) == 0) return;
        userAnswers.putString(questionIds.get(currentIndex), choice);
        showSelection(choice);
    }

    private void showSelection(String choice) {
        rbA.setChecked("A".equals(choice));
        rbB.setChecked("B".equals(choice));
        rbC.setChecked("C".equals(choice));
        rbD.setChecked("D".equals(choice));
    }

    private void displayQuestion() {

        Question q = listQuestions.get(currentIndex);

        // Hiển thị đoạn văn tương ứng
        tvPassage.setText(passageForQuestion.get(currentIndex));

        // Hiển thị câu hỏi
        tvQuestion.setText(q.getQuestion());

        // Hiển thị đáp án
        tvAnswerA.setText(q.getOptionA());
        tvAnswerB.setText(q.getOptionB());
        tvAnswerC.setText(q.getOptionC());
        tvAnswerD.setText(q.getOptionD());

        // Hiển thị lại đáp án đã chọn
        showSelection(userAnswers.getString(
                questionIds.get(currentIndex)));

        tvQuestionNumber.setText("Question "
                + (currentIndex + 1)
                + "/" + listQuestions.size());

        btnPrevious.setEnabled(currentIndex > 0);
        btnPrevious.setAlpha(currentIndex > 0 ? 1f : 0.5f);

        btnNext.setText(
                currentIndex == listQuestions.size() - 1
                        ? "Nộp bài" : "Next"
        );
    }

    private void questionFromDatabase() {

        tvQuestionNumber.setText("Part 7");
        tvQuestion.setText("Đang tải câu hỏi...");
        tvPassage.setText("");

        findViewById(R.id.rgAnswers).setVisibility(View.GONE);

        btnPrevious.setEnabled(false);
        btnNext.setEnabled(false);
        btnNext.setText("...");

        String testName = String.format(Locale.US, "test%02d", testId);

        FirebaseFirestore.getInstance()
                .collection("mock_tests")
                .document(testName)
                .collection("part07")
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (isFinishing() || isDestroyed() || submitted) return;

                    if (snapshot.isEmpty()) {
                        showLoadError("Đề " + testId
                                + " chưa có câu hỏi Part 7.");
                        return;
                    }

                    List<DocumentSnapshot> passages =
                            snapshot.getDocuments();

                    loadAllPassages(passages);

                })
                .addOnFailureListener(e -> {

                    if (isFinishing() || isDestroyed() || submitted) return;

                    showLoadError("Không tải được đoạn văn: "
                            + e.getMessage());
                });
    }
    private void loadAllPassages(List<DocumentSnapshot> passages) {

        List<Task<QuerySnapshot>> tasks = new ArrayList<>();

        // Lấy collection câu hỏi của từng đoạn văn
        for (DocumentSnapshot passage : passages) {

            tasks.add(passage.getReference()
                    .collection("question_part7")
                    .get());
        }

        // Chờ tất cả đoạn văn tải xong
        Tasks.whenAll(tasks)
                .addOnSuccessListener(unused -> {

                    if (isFinishing() || isDestroyed() || submitted) return;

                    listQuestions.clear();
                    questionIds.clear();
                    passageForQuestion.clear();

                    for (int i = 0; i < passages.size(); i++) {

                        DocumentSnapshot passage = passages.get(i);

                        String passageText =
                                passage.getString("passageText");

                        if (passageText == null || passageText.trim().isEmpty()) {
                            showLoadError("Thiếu nội dung " + passage.getId());
                            return;
                        }

                        QuerySnapshot snapshot = tasks.get(i).getResult();

                        List<DocumentSnapshot> docs =
                                new ArrayList<>(snapshot.getDocuments());

                        // Sắp xếp theo số thứ tự câu hỏi
                        docs.sort((a, b) ->
                                Long.compare(questionNumber(a), questionNumber(b)));

                        if (docs.size() < 2 || docs.size() > 5) {
                            showLoadError(passage.getId()
                                    + " phải có từ 2 đến 5 câu hỏi.");
                            return;
                        }

                        for (DocumentSnapshot doc : docs) {

                            Question q;

                            try {
                                q = doc.toObject(Question.class);
                            } catch (RuntimeException e) {
                                showLoadError("Sai dữ liệu " + doc.getId());
                                return;
                            }

                            if (q == null || q.getQuestion() == null
                                    || q.getOptionA() == null
                                    || q.getOptionB() == null
                                    || q.getOptionC() == null
                                    || q.getOptionD() == null
                                    || q.getCorrectAnswer() == null
                                    || !q.getCorrectAnswer().trim()
                                    .matches("[a-dA-D]")) {

                                showLoadError("Kiểm tra câu " + doc.getId());
                                return;
                            }

                            listQuestions.add(q);
                            questionIds.add(doc.getReference().getPath());
                            passageForQuestion.add(passageText);
                        }
                    }

                    if (listQuestions.size() != 54) {
                        showLoadError("Part 7 phải có đủ 54 câu hỏi.");
                        return;
                    }

                    if (submitDialog != null) submitDialog.dismiss();

                    currentIndex = Math.min(currentIndex,
                            listQuestions.size() - 1);

                    findViewById(R.id.rgAnswers).setVisibility(View.VISIBLE);

                    btnNext.setEnabled(true);

                    displayQuestion();

                })
                .addOnFailureListener(e -> {

                    if (isFinishing() || isDestroyed() || submitted) return;

                    showLoadError("Không tải được câu hỏi: "
                            + e.getMessage());
                });
    }



    private long questionNumber(DocumentSnapshot doc) {
        Object number = doc.get("questionNumber");
        return number instanceof Number ? ((Number) number).longValue() : Long.MAX_VALUE;
    }

    private void showLoadError(String message) {
        listQuestions.clear();
        questionIds.clear();
        passageForQuestion.clear();
        tvPassage.setText("");
        tvQuestion.setText(message);
        btnNext.setText("Tải lại");
        btnNext.setEnabled(true);
    }

    private void showSubmitDialog() {
        if (submitted || (submitDialog != null && submitDialog.isShowing())) return;
        boolean empty = listQuestions.isEmpty();
        submitDialog = new AlertDialog.Builder(this)
                .setTitle(empty ? "Chưa tải được đề" : "Nộp bài")
                .setMessage(empty ? "Thoát mà không ghi điểm?" :
                        "Bạn cần nộp bài trước khi thoát. Bạn có muốn nộp bài không?")
                .setNegativeButton("Tiếp tục làm bài", null)
                .setPositiveButton(empty ? "Thoát" : "Nộp bài", (dialog, which) -> {
                    if (empty) finish();
                    else submitTest();
                }).show();
    }

    private int calculateScore() {
        int correct = 0;
        for (int i = 0; i < listQuestions.size(); i++) {
            String choice = userAnswers.getString(questionIds.get(i), "");
            if (choice.equalsIgnoreCase(listQuestions.get(i).getCorrectAnswer().trim())) {
                correct++;
            }
        }
        return correct;
    }

    private void submitTest() {

        if (submitted) return;

        if (listQuestions.isEmpty()) {
            finish();
            return;
        }

        FirebaseUser user = FirebaseAuth.getInstance()
                .getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Vui lòng đăng nhập",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        submitted = true;

        if (submitDialog != null) submitDialog.dismiss();
        if (countdown != null) countdown.cancel();

        String uid = user.getUid();

        int correct = calculateScore();
        int total = listQuestions.size();

        int unanswered = 0;

        for (String id : questionIds) {
            if (!userAnswers.containsKey(id)) {
                unanswered++;
            }
        }

        int wrong = total - correct - unanswered;

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(uid)
                .collection("mock_test_results")
                .document(attemptId)
                .update("part7", correct)
                .addOnSuccessListener(unused -> {

                    Toast.makeText(this,
                            "Đã nộp bài: " + correct + "/" + total,
                            Toast.LENGTH_SHORT).show();

                    finish();
                })
                .addOnFailureListener(e -> {

                    submitted = false;

                    Toast.makeText(this,
                            "Lỗi lưu kết quả: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putBundle("answers", userAnswers);
        outState.putInt("index", currentIndex);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (testId <= 0 || submitted) return;
        TextView timer = findViewById(R.id.tvTimer);
        long remaining = ReadingTimer.getTimeLeft(this, testId);
        countdown = new CountDownTimer(remaining, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                long seconds = (millisUntilFinished + 999) / 1000;
                timer.setText(String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60));
            }

            @Override
            public void onFinish() {
                timer.setText("00:00");
                Toast.makeText(TestPart7.this,
                        R.string.reading_time_up, Toast.LENGTH_SHORT).show();
                submitTest();
            }
        }.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (countdown != null) {
            countdown.cancel();
        }
    }
}
