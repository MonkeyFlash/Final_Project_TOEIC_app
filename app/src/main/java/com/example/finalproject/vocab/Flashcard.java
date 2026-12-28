package com.example.finalproject.vocab;

import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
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
import java.util.Locale;
import java.util.HashSet;
import java.util.Set;
import java.util.Collections;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.SetOptions;

public class Flashcard extends AppCompatActivity {

    // Hiển thị tối đa 40 từ vựng theo thứ tự từ 1 đến 40
    int MAX_WORDS = 40;

    // 1. Khai báo các view trên giao diện
    TextView btnBack, tvTopicTitle, tvWordProgress;
    LinearLayout cardFlashcard;
    TextView btnSpeaker, tvWord, tvPronunciation, tvWordType;
    View dividerLine;
    TextView tvMeaning, tvExample, tvFlip;
    private Button btnMarkLearned;
    private final Set<String> learned = new HashSet<>();
    private final Set<String> saving = new HashSet<>();
    private String uid;
    Button btnPrev, btnNext, btnPracticeNow;

    // 2. Dữ liệu và Firestore
    FirebaseFirestore db;
    ArrayList<VocabularyItem> listWords = new ArrayList<>();
    int currentIndex = 0;
    int topicId = 1;
    String topicName = "";

    // Trạng thái thẻ đang lật hay chưa (false: mặt trước, true: mặt sau)
    boolean isFlipped = false;

    // Công cụ đọc phát âm tiếng Anh
    TextToSpeech tts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.vocabulary_activity_flashcard);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Nhận dữ liệu truyền từ VocabList sang
        topicId = getIntent().getIntExtra("topicId", 1);
        topicName = getIntent().getStringExtra("topicName");

        // Khởi tạo Firestore và TextToSpeech
        db = FirebaseFirestore.getInstance();
        initTextToSpeech();

        initViews();
        setupEvents();
        uid = FirebaseAuth.getInstance().getUid();
        if (uid != null) {
            db.collection("users").document(uid).get().addOnSuccessListener(this, profile -> {
                learned.addAll(VocabProgressHelper.learnedIds(profile));
                refreshLearnedButton();
            });
        }

        // Tải danh sách từ vựng từ Firebase
        loadWordsFromDatabase();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        tvTopicTitle = findViewById(R.id.tvTopicTitle);
        tvWordProgress = findViewById(R.id.tvWordProgress);

        cardFlashcard = findViewById(R.id.cardFlashcard);
        btnSpeaker = findViewById(R.id.btnSpeaker);
        tvWord = findViewById(R.id.tvWord);
        tvPronunciation = findViewById(R.id.tvPronunciation);
        tvWordType = findViewById(R.id.tvWordType);

        dividerLine = findViewById(R.id.dividerLine);
        tvMeaning = findViewById(R.id.tvMeaning);
        tvExample = findViewById(R.id.tvExample);
        tvFlip = findViewById(R.id.tvFlip);

        btnMarkLearned = findViewById(R.id.btnMarkLearned);
        btnPrev = findViewById(R.id.btnPrev);
        btnNext = findViewById(R.id.btnNext);
        btnPracticeNow = findViewById(R.id.btnPracticeNow);

        if (topicName != null && !topicName.isEmpty()) {
            tvTopicTitle.setText(topicName);
        }
    }

    // Khởi tạo bộ phát âm TextToSpeech chuẩn giọng tiếng Anh (US)
    private void initTextToSpeech() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
            }
        });
    }

    private void setupEvents() {
        // Nút quay lại
        btnMarkLearned.setOnClickListener(v -> markCurrentWordLearned());
        btnBack.setOnClickListener(v -> finish());

        // Bấm vào thẻ hoặc dòng chữ "Chạm để xem nghĩa" để lật thẻ
        cardFlashcard.setOnClickListener(v -> flipCard());
        tvFlip.setOnClickListener(v -> flipCard());

        // Nút loa: phát âm từ hiện tại
        btnSpeaker.setOnClickListener(v -> speakCurrentWord());

        // Nút chuyển từ trước, từ sau và nút luyện tập Quiz
        btnPrev.setOnClickListener(v -> showPrevWord());
        btnNext.setOnClickListener(v -> showNextWord());
        btnPracticeNow.setOnClickListener(v -> openQuiz());
    }

    // Tải từ vựng từ Firestore theo topicId (lần lượt từ 1 đến 40)
    private void loadWordsFromDatabase() {
        db.collection("vocabulary")
                .whereEqualTo("topic", topicId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    listWords.clear();

                    for (DocumentSnapshot document : queryDocumentSnapshots) {
                        if (listWords.size() >= MAX_WORDS) {
                            break;
                        }
                        VocabularyItem item = document.toObject(VocabularyItem.class);
                        if (item != null) {
                            item.setId(document.getId());
                            listWords.add(item);
                        }
                    }

                    if (!listWords.isEmpty()) {
                        currentIndex = 0;
                        displayCurrentCard();
                    } else {
                        Toast.makeText(this, "Chưa có từ vựng nào trong chủ đề này", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Lỗi tải từ vựng: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                );
    }

    // Hiển thị dữ liệu của từ vựng hiện tại lên thẻ
    private void displayCurrentCard() {
        if (listWords.isEmpty() || currentIndex >= listWords.size()) return;

        refreshLearnedButton();
        VocabularyItem currentItem = listWords.get(currentIndex);

        // Cập nhật số thứ tự: Ví dụ "1/40"
        tvWordProgress.setText((currentIndex + 1) + "/" + listWords.size());

        // Điền thông tin từ vựng
        tvWord.setText(currentItem.getWord());
        tvPronunciation.setText(currentItem.getPronunciation());
        tvWordType.setText("(" + currentItem.getPOS() + ")");
        tvMeaning.setText(currentItem.getMeaning());
        tvExample.setText(currentItem.getExample());

        // Reset về mặt trước: Ẩn nghĩa và ví dụ
        isFlipped = false;
        hideMeaning();

        // Cập nhật trạng thái các nút điều hướng
        updateNavigationButtons();
    }

    // Bật/tắt nút Từ trước và đổi Từ sau thành Luyện tập ngay ở từ cuối cùng
    private void updateNavigationButtons() {
        boolean isFirst = (currentIndex == 0);
        btnPrev.setEnabled(!isFirst);
        btnPrev.setAlpha(isFirst ? 0.5f : 1.0f);

        boolean isLast = (currentIndex == listWords.size() - 1);
        if (isLast) {
            btnNext.setVisibility(View.GONE);
            btnPracticeNow.setVisibility(View.VISIBLE);
        } else {
            btnNext.setVisibility(View.VISIBLE);
            btnPracticeNow.setVisibility(View.GONE);
        }
    }

    // Quay lại từ trước
    private void showPrevWord() {
        if (currentIndex > 0) {
            currentIndex--;
            displayCurrentCard();
        }
    }

    // Chuyển sang từ sau
    private void refreshLearnedButton() {
        if (listWords.isEmpty()) return;
        String id = listWords.get(currentIndex).getId();
        boolean marked = learned.contains(id);
        btnMarkLearned.setEnabled(uid != null && !marked && !saving.contains(id));
        btnMarkLearned.setText(marked ? "Đã thuộc" : saving.contains(id) ? "Đang lưu…" : "Thuộc");
    }

    private void markCurrentWordLearned() {
        if (listWords.isEmpty() || uid == null || !uid.equals(FirebaseAuth.getInstance().getUid())) return;
        String id = listWords.get(currentIndex).getId();
        if (id == null || learned.contains(id) || !saving.add(id)) return;
        refreshLearnedButton();
        db.collection("users").document(uid)
                .set(Collections.singletonMap(VocabProgressHelper.LEARNED_IDS,
                        FieldValue.arrayUnion(id)), SetOptions.merge())
                .addOnCompleteListener(task -> {
                    saving.remove(id);
                    if (!uid.equals(FirebaseAuth.getInstance().getUid())) return;
                    if (task.isSuccessful()) {
                        learned.add(id);
                        VocabProgressHelper.saveWordLearned(getApplicationContext(), topicId, id, true);
                    }
                    if (isFinishing() || isDestroyed()) return;
                    refreshLearnedButton();
                    if (!task.isSuccessful()) {
                        Toast.makeText(this, "Chưa lưu được từ. Hãy thử lại.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void showNextWord() {
        if (currentIndex < listWords.size() - 1) {
            currentIndex++;
            displayCurrentCard();
        }
    }

    // Chuyển sang màn hình Quiz để luyện tập ngay
    private void openQuiz() {
        Intent intent = new Intent(Flashcard.this, VocabQuiz.class);
        intent.putExtra("topicId", topicId);
        intent.putExtra("topicName", topicName);
        startActivity(intent);
        finish();
    }

    // Lật thẻ qua lại giữa mặt trước (Từ vựng) và mặt sau (Nghĩa + Ví dụ)
    private void flipCard() {
        if (isFlipped) {
            hideMeaning();
            isFlipped = false;
        } else {
            showMeaning();
            isFlipped = true;
        }
    }

    // Ẩn nghĩa tiếng Việt (Mặt trước)
    private void hideMeaning() {
        dividerLine.setVisibility(View.GONE);
        tvMeaning.setVisibility(View.GONE);
        tvExample.setVisibility(View.GONE);
        tvFlip.setText("↻ Chạm để xem nghĩa");
    }

    // Hiện nghĩa tiếng Việt (Mặt sau)
    private void showMeaning() {
        dividerLine.setVisibility(View.VISIBLE);
        tvMeaning.setVisibility(View.VISIBLE);
        tvExample.setVisibility(View.VISIBLE);
        tvFlip.setText("↻ Chạm để ẩn nghĩa");
    }

    // Phát âm từ vựng bằng TextToSpeech
    private void speakCurrentWord() {
        if (listWords.isEmpty() || currentIndex >= listWords.size()) return;
        String word = listWords.get(currentIndex).getWord();
        if (tts != null && word != null && !word.isEmpty()) {
            tts.speak(word, TextToSpeech.QUEUE_FLUSH, null, null);
        }
    }

    // Giải phóng tài nguyên khi thoát màn hình
    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
