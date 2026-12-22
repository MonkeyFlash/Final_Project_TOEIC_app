package com.example.finalproject.vocab;

import android.content.Intent;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.finalproject.R;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Locale;

public class VocabList extends AppCompatActivity {

    TextView btnBack, btnSearch, tvTopicName, tvProgressDetail, tvWordCount, tvProgressPercent;
    EditText edtSearchWord;
    ProgressBar progressVocabulary;
    TextView btnStudyFlashcard, btnQuiz;

    // RecyclerView và Adapter hiển thị danh sách từ vựng
    RecyclerView rvVocabulary;
    VocabAdapter vocabAdapter;
    ArrayList<VocabularyItem> allWords = new ArrayList<>();  // Lưu toàn bộ từ của chủ đề
    ArrayList<VocabularyItem> listWords = new ArrayList<>(); // Lưu danh sách đang hiển thị (sau khi lọc)

    FirebaseFirestore db;
    int topicId = 1;
    String topicName = "";

    // Bộ phát âm TextToSpeech
    TextToSpeech tts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.vocabulary_activity_list);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Nhận dữ liệu truyền từ VocabTopic
        topicId = getIntent().getIntExtra("topicId", 1);
        topicName = getIntent().getStringExtra("topicName");

        initViews();
        setupRecyclerView();
        initTextToSpeech();

        db = FirebaseFirestore.getInstance();

        setupEvents();

        // Lấy danh sách từ vựng từ Firebase
        vocabularyFromDatabase();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Cập nhật lại tiến độ khi người dùng học Flashcard hoặc Quiz xong quay về
        if (!allWords.isEmpty()) {
            refreshLearnedProgress();
        }
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnSearch = findViewById(R.id.btnSearch);
        edtSearchWord = findViewById(R.id.edtSearchWord);
        tvTopicName = findViewById(R.id.tvTopicName);
        tvProgressDetail = findViewById(R.id.tvProgressDetail);
        tvWordCount = findViewById(R.id.tvWordCount);
        tvProgressPercent = findViewById(R.id.tvProgressPercent);
        progressVocabulary = findViewById(R.id.progressVocabulary);
        btnStudyFlashcard = findViewById(R.id.btnStudyFLashCard);
        btnQuiz = findViewById(R.id.btnQuiz);
        rvVocabulary = findViewById(R.id.rvVocabulary);

        if (topicName != null && !topicName.isEmpty()) {
            tvTopicName.setText(topicName);
        }
    }

    // Thiết lập RecyclerView và Adapter
    private void setupRecyclerView() {
        rvVocabulary.setLayoutManager(new LinearLayoutManager(this));
        rvVocabulary.setNestedScrollingEnabled(false);

        vocabAdapter = new VocabAdapter(
                this,
                listWords,
                word -> speakWord(word),
                (item, position) -> toggleWordLearned(item, position)
        );
        rvVocabulary.setAdapter(vocabAdapter);
    }

    // Khởi tạo TextToSpeech để phát âm tiếng Anh
    private void initTextToSpeech() {
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.US);
            }
        });
    }

    private void setupEvents() {
        btnBack.setOnClickListener(v -> finish());

        // Bấm nút kính lúp để ẩn/hiện ô tìm kiếm
        btnSearch.setOnClickListener(v -> {
            if (edtSearchWord.getVisibility() == View.VISIBLE) {
                edtSearchWord.setText("");
                edtSearchWord.setVisibility(View.GONE);
            } else {
                edtSearchWord.setVisibility(View.VISIBLE);
                edtSearchWord.requestFocus();
            }
        });

        // Lọc từ vựng ngay khi gõ chữ vào ô tìm kiếm
        edtSearchWord.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterWords(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        // Mở màn hình Flashcard
        btnStudyFlashcard.setOnClickListener(v -> {
            Intent intent = new Intent(VocabList.this, Flashcard.class);
            intent.putExtra("topicId", topicId);
            intent.putExtra("topicName", topicName);
            startActivity(intent);
        });

        // Mở màn hình Quiz từ vựng
        btnQuiz.setOnClickListener(v -> {
            Intent intent = new Intent(VocabList.this, VocabQuiz.class);
            intent.putExtra("topicId", topicId);
            intent.putExtra("topicName", topicName);
            startActivity(intent);
        });
    }

    // Lọc danh sách từ theo từ tiếng Anh, nghĩa tiếng Việt hoặc từ loại
    private void filterWords(String query) {
        String key = query.trim().toLowerCase();
        listWords.clear();

        if (key.isEmpty()) {
            listWords.addAll(allWords);
        } else {
            for (VocabularyItem item : allWords) {
                String word = item.getWord() != null ? item.getWord().toLowerCase() : "";
                String meaning = item.getMeaning() != null ? item.getMeaning().toLowerCase() : "";
                String pos = item.getPOS() != null ? item.getPOS().toLowerCase() : "";

                if (word.contains(key) || meaning.contains(key) || pos.contains(key)) {
                    listWords.add(item);
                }
            }
        }
        vocabAdapter.notifyDataSetChanged();
    }

    // Đổi trạng thái Learned / Mark learned và lưu lên Firestore
    private void toggleWordLearned(VocabularyItem item, int position) {
        boolean oldState = item.isLearned();
        boolean newState = !oldState;

        // Cập nhật giao diện trước cho mượt
        item.setLearned(newState);
        vocabAdapter.notifyItemChanged(position);
        updateProgressUI();

        String statusText = newState ? "learned" : "unlearned";
        VocabProgressHelper.saveWordProgress(
                item.getId(),
                topicId,
                item.getWord(),
                newState,
                statusText,
                0L,
                (success, errorMessage) -> {
                    if (!success) {
                        // Nếu lưu lỗi thì trả lại trạng thái cũ
                        item.setLearned(oldState);
                        vocabAdapter.notifyItemChanged(position);
                        updateProgressUI();
                        Toast.makeText(VocabList.this, "Lỗi lưu tiến độ: " + errorMessage, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    // Phát âm từ vựng bằng TextToSpeech
    private void speakWord(String word) {
        if (tts != null && word != null && !word.isEmpty()) {
            tts.speak(word, TextToSpeech.QUEUE_FLUSH, null, null);
        }
    }

    // Lấy từ vựng từ Firestore theo topicId
    private void vocabularyFromDatabase() {
        db.collection("vocabulary")
                .whereEqualTo("topic", topicId)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    allWords.clear();

                    for (DocumentSnapshot document : queryDocumentSnapshots) {
                        VocabularyItem item = document.toObject(VocabularyItem.class);
                        if (item != null) {
                            item.setId(document.getId());
                            allWords.add(item);
                        }
                    }

                    refreshLearnedProgress();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Lỗi tải từ vựng: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // Tải danh sách từ đã học của người dùng và cập nhật giao diện
    private void refreshLearnedProgress() {
        VocabProgressHelper.loadLearnedIdsForTopic(topicId, learnedIds -> {
            for (VocabularyItem item : allWords) {
                if (item.getId() != null && learnedIds.contains(item.getId())) {
                    item.setLearned(true);
                } else {
                    item.setLearned(false);
                }
            }
            filterWords(edtSearchWord.getText().toString());
            updateProgressUI();
        });
    }

    // Cập nhật Progress Card và Word Count khớp với số từ đã học thực tế
    private void updateProgressUI() {
        int totalWords = allWords.size();
        int learnedWords = 0;
        for (VocabularyItem item : allWords) {
            if (item.isLearned()) {
                learnedWords++;
            }
        }

        int percent = 0;
        if (totalWords > 0) {
            percent = learnedWords * 100 / totalWords;
        }

        tvProgressPercent.setText(percent + "%");

        if (totalWords > 0) {
            progressVocabulary.setMax(totalWords);
        } else {
            progressVocabulary.setMax(1);
        }
        progressVocabulary.setProgress(learnedWords);

        tvProgressDetail.setText(learnedWords + "/" + totalWords + " words learned · " + (totalWords - learnedWords) + " to review");
        tvWordCount.setText(totalWords + " words · " + learnedWords + " learned");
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
