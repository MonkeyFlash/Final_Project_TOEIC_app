package com.example.finalproject.vocab;

import android.graphics.Color;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

public class VocabQuiz extends AppCompatActivity {

    int MAX_QUESTIONS = 10;

    TextView btnBack, tvQuizTopicTitle, tvQuizProgress, tvQuizScore;
    TextView btnQuizSpeaker, tvQuizWord, tvQuizPronunciation, tvQuizPos;
    LinearLayout optionA, optionB, optionC, optionD;
    TextView tvOptionA, tvOptionB, tvOptionC, tvOptionD;
    LinearLayout layoutQuizFeedback;
    TextView tvFeedbackTitle, tvQuizExample;
    Button btnQuizNext;

    ScrollView layoutQuizContent;
    LinearLayout layoutQuizResult;
    TextView tvResultScore, tvResultPercent, tvResultMessage;
    Button btnRetryQuiz, btnBackToList;

    FirebaseFirestore db;
    TextToSpeech tts;

    int topicId = 1;
    String topicName = "";

    ArrayList<VocabularyItem> topicWords = new ArrayList<>();
    ArrayList<VocabularyItem> allSampleWords = new ArrayList<>();
    ArrayList<QuizQuestion> quizQuestions = new ArrayList<>();

    int currentQuestionIndex = 0;
    int score = 0;
    boolean answered = false;

    // Lớp lưu 1 câu hỏi trắc nghiệm gồm từ vựng, 4 đáp án và vị trí đáp án đúng
    class QuizQuestion {
        VocabularyItem wordItem;
        ArrayList<String> options;
        int correctIndex;

        QuizQuestion(VocabularyItem wordItem, ArrayList<String> options, int correctIndex) {
            this.wordItem = wordItem;
            this.options = options;
            this.correctIndex = correctIndex;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.vocabulary_activity_quiz);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        topicId = getIntent().getIntExtra("topicId", 1);
        topicName = getIntent().getStringExtra("topicName");

        db = FirebaseFirestore.getInstance();
        initTextToSpeech();
        initViews();
        setupEvents();
        loadTopicWords();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvQuizTopicTitle = findViewById(R.id.tvQuizTopicTitle);
        tvQuizProgress = findViewById(R.id.tvQuizProgress);
        tvQuizScore = findViewById(R.id.tvQuizScore);

        btnQuizSpeaker = findViewById(R.id.btnQuizSpeaker);
        tvQuizWord = findViewById(R.id.tvQuizWord);
        tvQuizPronunciation = findViewById(R.id.tvQuizPronunciation);
        tvQuizPos = findViewById(R.id.tvQuizPos);

        optionA = findViewById(R.id.optionA);
        optionB = findViewById(R.id.optionB);
        optionC = findViewById(R.id.optionC);
        optionD = findViewById(R.id.optionD);

        tvOptionA = findViewById(R.id.tvOptionA);
        tvOptionB = findViewById(R.id.tvOptionB);
        tvOptionC = findViewById(R.id.tvOptionC);
        tvOptionD = findViewById(R.id.tvOptionD);

        layoutQuizFeedback = findViewById(R.id.layoutQuizFeedback);
        tvFeedbackTitle = findViewById(R.id.tvFeedbackTitle);
        tvQuizExample = findViewById(R.id.tvQuizExample);
        btnQuizNext = findViewById(R.id.btnQuizNext);

        layoutQuizContent = findViewById(R.id.layoutQuizContent);
        layoutQuizResult = findViewById(R.id.layoutQuizResult);
        tvResultScore = findViewById(R.id.tvResultScore);
        tvResultPercent = findViewById(R.id.tvResultPercent);
        tvResultMessage = findViewById(R.id.tvResultMessage);
        btnRetryQuiz = findViewById(R.id.btnRetryQuiz);
        btnBackToList = findViewById(R.id.btnBackToList);

        if (topicName != null && !topicName.isEmpty()) {
            tvQuizTopicTitle.setText(topicName + " · Quiz");
        }
    }

    private void initTextToSpeech() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
            }
        });
    }

    private void setupEvents() {
        btnBack.setOnClickListener(v -> finish());
        btnBackToList.setOnClickListener(v -> finish());

        btnQuizSpeaker.setOnClickListener(v -> speakCurrentWord());

        optionA.setOnClickListener(v -> selectOption(0));
        optionB.setOnClickListener(v -> selectOption(1));
        optionC.setOnClickListener(v -> selectOption(2));
        optionD.setOnClickListener(v -> selectOption(3));

        btnQuizNext.setOnClickListener(v -> {
            currentQuestionIndex++;
            if (currentQuestionIndex < quizQuestions.size()) {
                displayQuestion();
            } else {
                showResultScreen();
            }
        });

        btnRetryQuiz.setOnClickListener(v -> startQuizSession());
    }

    // Tải từ vựng của chủ đề hiện tại từ Firestore
    private void loadTopicWords() {
        db.collection("vocabulary")
                .whereEqualTo("topic", topicId)
                .get()
                .addOnSuccessListener(snapshots -> {
                    topicWords.clear();
                    for (DocumentSnapshot doc : snapshots) {
                        VocabularyItem item = doc.toObject(VocabularyItem.class);
                        if (item != null && item.getMeaning() != null && !item.getMeaning().trim().isEmpty()) {
                            item.setId(doc.getId());
                            topicWords.add(item);
                        }
                    }

                    if (topicWords.isEmpty()) {
                        Toast.makeText(this, "Chưa có từ vựng nào để tạo Quiz", Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }

                    // Nếu chủ đề có ít hơn 4 từ thì tải thêm từ chủ đề khác làm đáp án nhiễu
                    if (topicWords.size() < 4) {
                        loadExtraWrongOptions();
                    } else {
                        allSampleWords.clear();
                        allSampleWords.addAll(topicWords);
                        startQuizSession();
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi tải dữ liệu Quiz: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    finish();
                });
    }

    private void loadExtraWrongOptions() {
        db.collection("vocabulary")
                .limit(20)
                .get()
                .addOnSuccessListener(snapshots -> {
                    allSampleWords.clear();
                    allSampleWords.addAll(topicWords);
                    for (DocumentSnapshot doc : snapshots) {
                        VocabularyItem item = doc.toObject(VocabularyItem.class);
                        if (item != null && item.getMeaning() != null && !item.getMeaning().trim().isEmpty()) {
                            allSampleWords.add(item);
                        }
                    }
                    startQuizSession();
                })
                .addOnFailureListener(e -> {
                    allSampleWords.clear();
                    allSampleWords.addAll(topicWords);
                    startQuizSession();
                });
    }

    // Tạo bộ câu hỏi và bắt đầu làm bài
    private void startQuizSession() {
        quizQuestions.clear();
        ArrayList<VocabularyItem> shuffled = new ArrayList<>(topicWords);
        Collections.shuffle(shuffled);

        int count = Math.min(MAX_QUESTIONS, shuffled.size());
        for (int i = 0; i < count; i++) {
            QuizQuestion question = createQuestion(shuffled.get(i));
            quizQuestions.add(question);
        }

        currentQuestionIndex = 0;
        score = 0;
        tvQuizScore.setText("Score: 0");

        layoutQuizResult.setVisibility(View.GONE);
        layoutQuizContent.setVisibility(View.VISIBLE);
        displayQuestion();
    }

    // Tạo 1 câu hỏi gồm 1 đáp án đúng và 3 đáp án sai
    private QuizQuestion createQuestion(VocabularyItem target) {
        String correctMeaning = target.getMeaning().trim();
        ArrayList<String> wrongMeanings = new ArrayList<>();

        ArrayList<VocabularyItem> candidates = new ArrayList<>(allSampleWords);
        Collections.shuffle(candidates);
        for (VocabularyItem candidate : candidates) {
            if (candidate.getMeaning() == null) continue;
            String meaning = candidate.getMeaning().trim();
            if (!meaning.isEmpty()
                    && !meaning.equalsIgnoreCase(correctMeaning)
                    && !wrongMeanings.contains(meaning)) {
                wrongMeanings.add(meaning);
                if (wrongMeanings.size() == 3) break;
            }
        }

        // Dự phòng nếu ngân hàng dữ liệu có quá ít từ
        String[] backupMeanings = {
                "cuộc họp nội bộ",
                "kế hoạch tài chính",
                "chuyến công tác",
                "hợp đồng lao động"
        };
        for (String backup : backupMeanings) {
            if (wrongMeanings.size() == 3) break;
            if (!backup.equalsIgnoreCase(correctMeaning) && !wrongMeanings.contains(backup)) {
                wrongMeanings.add(backup);
            }
        }

        ArrayList<String> options = new ArrayList<>();
        options.add(correctMeaning);
        options.addAll(wrongMeanings);
        Collections.shuffle(options);

        int correctIndex = options.indexOf(correctMeaning);
        return new QuizQuestion(target, options, correctIndex);
    }

    // Hiển thị câu hỏi hiện tại lên màn hình
    private void displayQuestion() {
        if (currentQuestionIndex >= quizQuestions.size()) return;

        answered = false;
        QuizQuestion q = quizQuestions.get(currentQuestionIndex);
        VocabularyItem item = q.wordItem;

        tvQuizProgress.setText("Question " + (currentQuestionIndex + 1) + "/" + quizQuestions.size());
        tvQuizWord.setText(item.getWord());

        if (item.getPronunciation() != null) {
            tvQuizPronunciation.setText(item.getPronunciation());
        } else {
            tvQuizPronunciation.setText("");
        }

        if (item.getPOS() != null && !item.getPOS().isEmpty()) {
            tvQuizPos.setText("(" + item.getPOS() + ")");
        } else {
            tvQuizPos.setText("");
        }

        tvOptionA.setText(q.options.get(0));
        tvOptionB.setText(q.options.get(1));
        tvOptionC.setText(q.options.get(2));
        tvOptionD.setText(q.options.get(3));

        resetOptionStyles();
        layoutQuizFeedback.setVisibility(View.GONE);
        btnQuizNext.setVisibility(View.GONE);

        if (currentQuestionIndex == quizQuestions.size() - 1) {
            btnQuizNext.setText("Finish Quiz");
        } else {
            btnQuizNext.setText("Next Question");
        }
    }

    // Xử lý khi người dùng chọn 1 trong 4 đáp án
    private void selectOption(int selectedIndex) {
        if (answered || currentQuestionIndex >= quizQuestions.size()) return;
        answered = true;

        QuizQuestion q = quizQuestions.get(currentQuestionIndex);
        boolean isCorrect = (selectedIndex == q.correctIndex);

        // Tô xanh đáp án đúng
        setOptionBackground(q.correctIndex, R.drawable.bg_card_green);

        if (!isCorrect) {
            // Tô vàng đáp án chọn sai
            setOptionBackground(selectedIndex, R.drawable.bg_status_progress);
            tvFeedbackTitle.setText("✗ Chưa chính xác! Đáp án đúng: " + q.options.get(q.correctIndex));
            tvFeedbackTitle.setTextColor(Color.parseColor("#D93025"));
            layoutQuizFeedback.setBackgroundResource(R.drawable.bg_status_progress);
        } else {
            score++;
            tvQuizScore.setText("Score: " + score);
            tvFeedbackTitle.setText("✓ Chính xác!");
            tvFeedbackTitle.setTextColor(Color.parseColor("#159B4B"));
            layoutQuizFeedback.setBackgroundResource(R.drawable.bg_card_green);

            // Tự động lưu trạng thái đã học lên Firestore khi trả lời đúng
            long threeDaysLater = System.currentTimeMillis() + 3L * 24 * 60 * 60 * 1000;
            VocabProgressHelper.saveWordProgress(
                    q.wordItem.getId(),
                    topicId,
                    q.wordItem.getWord(),
                    true,
                    "quiz_correct",
                    threeDaysLater,
                    null
            );
        }

        String example = q.wordItem.getExample();
        if (example != null && !example.trim().isEmpty()) {
            tvQuizExample.setVisibility(View.VISIBLE);
            tvQuizExample.setText("Example: " + example);
        } else {
            tvQuizExample.setVisibility(View.GONE);
        }

        layoutQuizFeedback.setVisibility(View.VISIBLE);
        btnQuizNext.setVisibility(View.VISIBLE);
    }

    private void setOptionBackground(int index, int backgroundResId) {
        if (index == 0) optionA.setBackgroundResource(backgroundResId);
        else if (index == 1) optionB.setBackgroundResource(backgroundResId);
        else if (index == 2) optionC.setBackgroundResource(backgroundResId);
        else if (index == 3) optionD.setBackgroundResource(backgroundResId);
    }

    private void resetOptionStyles() {
        optionA.setBackgroundResource(R.drawable.bg_answer_option);
        optionB.setBackgroundResource(R.drawable.bg_answer_option);
        optionC.setBackgroundResource(R.drawable.bg_answer_option);
        optionD.setBackgroundResource(R.drawable.bg_answer_option);
    }

    // Hiển thị màn hình kết quả và lưu lịch sử bài Quiz
    private void showResultScreen() {
        int total = quizQuestions.size();
        int percent = 0;
        if (total > 0) {
            percent = score * 100 / total;
        }

        layoutQuizContent.setVisibility(View.GONE);
        layoutQuizResult.setVisibility(View.VISIBLE);

        tvResultScore.setText(score + " / " + total);
        tvResultPercent.setText("Accuracy: " + percent + "%");

        if (percent >= 80) {
            tvResultMessage.setText("Xuất sắc! Các từ trả lời đúng đã được đánh dấu Learned trên Firestore.");
        } else if (percent >= 50) {
            tvResultMessage.setText("Khá tốt! Hãy ôn lại các từ còn nhầm lẫn bằng Flashcard nhé.");
        } else {
            tvResultMessage.setText("Cố gắng lên! Bạn có thể luyện lại với Flashcard trước khi làm Quiz.");
        }

        VocabProgressHelper.saveQuizResult(topicId, topicName, score, total);
    }

    private void speakCurrentWord() {
        if (currentQuestionIndex >= quizQuestions.size()) return;
        String word = quizQuestions.get(currentQuestionIndex).wordItem.getWord();
        if (tts != null && word != null && !word.isEmpty()) {
            tts.speak(word, TextToSpeech.QUEUE_FLUSH, null, null);
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
