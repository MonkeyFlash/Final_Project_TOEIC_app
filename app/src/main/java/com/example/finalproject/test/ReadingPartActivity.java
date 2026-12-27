package com.example.finalproject.test;

import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.ImageButton;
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
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

abstract class ReadingPartActivity extends AppCompatActivity {
    protected abstract int partNumber();
    protected abstract int layout();
    private int part;
    private ReadingDraft localDraft;
    private ImageButton btnFlagQuestion;
    private CountDownTimer countdown;
    private int testId, currentIndex;
    private long sectionEndMs;
    private ListenerRegistration sectionListener;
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
        part = partNumber();
        setContentView(layout());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        testId = getIntent().getIntExtra("testId", -1);
        sectionEndMs = getIntent().getLongExtra("sectionEndMs", 0);
        String attemptId = getIntent().getStringExtra("attemptId");

        if (testId <= 0 || attemptId == null || attemptId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy lượt thi",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            finish();
            return;
        }

        localDraft = new ReadingDraft(this, uid, attemptId);
        currentIndex = localDraft.position(part);
        Bundle draft = getIntent().getBundleExtra("draft");
        if (draft != null) userAnswers = new Bundle(draft);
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
        btnFlagQuestion = findViewById(R.id.btnFlagQuestion);
        btnFlagQuestion.setOnClickListener(v -> {
            if (questionIds.isEmpty() || remainingTime() == 0) return;
            localDraft.toggleFlag(part, questionIds.get(currentIndex), currentIndex + 1);
            showFlag();
        });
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
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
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
                finish();
            }
        });
    }

    private void answer() {
        findViewById(R.id.optionA).setOnClickListener(v -> selectAnswer("A"));
        findViewById(R.id.optionB).setOnClickListener(v -> selectAnswer("B"));
        findViewById(R.id.optionC).setOnClickListener(v -> selectAnswer("C"));
        findViewById(R.id.optionD).setOnClickListener(v -> selectAnswer("D"));
    }

    private long remainingTime() {
        return Math.max(0, sectionEndMs - System.currentTimeMillis());
    }

    private void selectAnswer(String choice) {
        if (listQuestions.isEmpty() || remainingTime() == 0) return;
        String path = questionIds.get(currentIndex);
        userAnswers.putString(path, choice);
        localDraft.choose(part, path, choice);
        showSelection(choice);
    }

    private void showSelection(String choice) {
        rbA.setChecked("A".equals(choice));
        rbB.setChecked("B".equals(choice));
        rbC.setChecked("C".equals(choice));
        rbD.setChecked("D".equals(choice));
    }

    private void showFlag() {
        boolean flagged = localDraft.isFlagged(part, questionIds.get(currentIndex));
        btnFlagQuestion.setImageResource(flagged ? R.drawable.ic_question_flagged : R.drawable.ic_question_flag);
        btnFlagQuestion.setContentDescription(getString(flagged ? R.string.unflag_question : R.string.flag_question));
        btnFlagQuestion.setVisibility(View.VISIBLE);
    }

    private void displayQuestion() {

        localDraft.rememberPosition(part, currentIndex);
        showFlag();
        Question q = listQuestions.get(currentIndex);

        // Hiển thị đoạn văn tương ứng
        if (tvPassage != null) tvPassage.setText(passageForQuestion.get(currentIndex));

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
                        ? "Về danh sách" : "Next"
        );
    }

    private void questionFromDatabase() {

        tvQuestionNumber.setText("Part " + part);
        tvQuestion.setText("Đang tải câu hỏi...");
        if (tvPassage != null) tvPassage.setText("");

        findViewById(R.id.rgAnswers).setVisibility(View.GONE);

        btnPrevious.setEnabled(false);
        btnNext.setEnabled(false);
        btnNext.setText("...");

        String testName = String.format(Locale.US, "test%02d", testId);

        FirebaseFirestore.getInstance()
                .collection("mock_tests")
                .document(testName)
                .collection("part0" + part)
                .get()
                .addOnSuccessListener(snapshot -> {

                    if (isFinishing() || isDestroyed()) return;

                    if (snapshot.isEmpty()) {
                        showLoadError("Đề " + testId
                                + " chưa có câu hỏi Part " + part + ".");
                        return;
                    }

                    List<DocumentSnapshot> passages =
                            snapshot.getDocuments();

                    if (part == 5) {
                        List<DocumentSnapshot> docs = new ArrayList<>(passages);
                        docs.sort((a, b) -> Long.compare(questionNumber(a), questionNumber(b)));
                        for (DocumentSnapshot doc : docs) {
                            if (!addQuestion(doc, "")) return;
                            if (listQuestions.size() == AttemptProgress.total(part)) break;
                        }
                        showQuestions();
                    } else {
                        loadAllPassages(passages);
                    }

                })
                .addOnFailureListener(e -> {

                    if (isFinishing() || isDestroyed()) return;

                    showLoadError("Không tải được đoạn văn: "
                            + e.getMessage());
                });
    }
    private void loadAllPassages(List<DocumentSnapshot> passages) {

        List<Task<QuerySnapshot>> tasks = new ArrayList<>();

        // Lấy collection câu hỏi của từng đoạn văn
        for (DocumentSnapshot passage : passages) {

            tasks.add(passage.getReference()
                    .collection(part == 6 ? "questions_part6" : "question_part7")
                    .get());
        }

        // Chờ tất cả đoạn văn tải xong
        Tasks.whenAll(tasks)
                .addOnSuccessListener(unused -> {

                    if (isFinishing() || isDestroyed()) return;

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

                        if (part == 6 ? docs.size() != 4 : docs.size() < 2 || docs.size() > 5) {
                            showLoadError("Sai số câu hỏi trong " + passage.getId());
                            return;
                        }
                        for (DocumentSnapshot doc : docs) {
                            if (!addQuestion(doc, passageText)) return;
                        }
                    }
                    showQuestions();
                })
                .addOnFailureListener(e -> {

                    if (isFinishing() || isDestroyed()) return;

                    showLoadError("Không tải được câu hỏi: "
                            + e.getMessage());
                });
    }



    private boolean addQuestion(DocumentSnapshot doc, String passageText) {
        Question q;

        try {
            q = doc.toObject(Question.class);
        } catch (RuntimeException e) {
            showLoadError("Sai dữ liệu " + doc.getId());
            return false;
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
            return false;
        }

        listQuestions.add(q);
        questionIds.add(doc.getReference().getPath());
        passageForQuestion.add(passageText);
        return true;
    }

    private void showQuestions() {
        int total = AttemptProgress.total(part);
        if (listQuestions.size() != total) {
            showLoadError("Part " + part + " phải có đủ " + total + " câu hỏi.");
            return;
        }
        if (!questionIds.containsAll(userAnswers.keySet())) {
            showLoadError("Đề đã thay đổi. Không thể khôi phục đầy đủ đáp án.");
            return;
        }

        currentIndex = Math.min(currentIndex,
                listQuestions.size() - 1);

        findViewById(R.id.rgAnswers).setVisibility(View.VISIBLE);

        btnNext.setEnabled(true);

        displayQuestion();

    }

    private long questionNumber(DocumentSnapshot doc) {
        Object number = doc.get("questionNumber");
        return number instanceof Number ? ((Number) number).longValue() : Long.MAX_VALUE;
    }

    private void showLoadError(String message) {
        listQuestions.clear();
        questionIds.clear();
        passageForQuestion.clear();
        if (tvPassage != null) tvPassage.setText("");
        tvQuestion.setText(message);
        btnNext.setText("Tải lại");
        btnNext.setEnabled(true);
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
        if (testId <= 0 || isFinishing()) return;
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            finish();
            return;
        }
        // Đóng màn đang làm nếu lượt thi đã nộp hoặc chuyển phần trên thiết bị khác.
        sectionListener = FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("mock_test_results").document(getIntent().getStringExtra("attemptId"))
                .addSnapshotListener((doc, error) -> {
                    if (doc == null || doc.getMetadata().isFromCache() || isFinishing() || isDestroyed()) return;
                    Long end = doc.getLong("readingEndMs");
                    if (!"in_progress".equals(doc.getString("status"))
                            || end == null || end != sectionEndMs) {
                        sectionEndMs = 0;
                        Toast.makeText(this, "Phần Reading đã kết thúc.", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
        TextView timer = findViewById(R.id.tvTimer);
        long remaining = remainingTime();
        countdown = new CountDownTimer(remaining, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                long seconds = (millisUntilFinished + 999) / 1000;
                timer.setText(String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60));
            }

            @Override
            public void onFinish() {
                timer.setText("00:00");
                Toast.makeText(ReadingPartActivity.this,
                        R.string.reading_time_up, Toast.LENGTH_SHORT).show();
                finish();
            }
        }.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (sectionListener != null) {
            sectionListener.remove();
            sectionListener = null;
        }
        if (countdown != null) {
            countdown.cancel();
        }
    }
}
