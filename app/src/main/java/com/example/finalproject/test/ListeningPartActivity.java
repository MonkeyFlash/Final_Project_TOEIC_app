package com.example.finalproject.test;

import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.finalproject.R;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Source;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Màn làm Listening trong Thi thử cho Part 1–4. Subclass chỉ cung cấp Part và layout;
 * activity tải dữ liệu, dựng unit/câu, điều phối audio và deadline. Audio chỉ phát một lượt;
 * đáp án/cờ/vị trí/trạng thái đã phát nằm trong ReadingDraft local đến khi nộp cả bài.
 */
abstract class ListeningPartActivity extends AppCompatActivity {
    protected abstract int partNumber();
    protected abstract int layout();

    private int part;
    private int testId;
    private long sectionEndMs;
    private String attemptId;
    private String uid;
    private ReadingDraft localDraft;
    private MockListeningAudioPlayer player;
    private CountDownTimer countdown;
    private ListenerRegistration sectionListener;

    private final ArrayList<ListeningMockData.Unit> units = new ArrayList<>();
    private final Map<String, Integer> questionOrder = new HashMap<>();
    private final Map<String, String> answers = new HashMap<>();
    private int currentIndex;
    private int loadToken;
    private int renderToken;
    private int audioRenderToken = -1;
    private boolean started;
    private boolean loaded;
    private boolean locked;
    private boolean imageReady;
    private String lastRenderedKey;
    private AlertDialog exitDialog;

    private TextView tvPartTitle, tvProgress, tvTimer, tvAudioStatus;
    private TextView btnBack, btnRetryAudio, btnRetryImage, btnRetryLoad, tvStateMessage;
    private TextView btnPrevious, btnNext;
    private ProgressBar audioProgress, loadingSpinner;
    private ImageView ivQuestionImage;
    private ScrollView contentScroll;
    private View statePanel;
    private LinearLayout questionContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        part = partNumber();
        // TestPart1..4 cung cấp Part và layout resource qua hai method override; Activity
        // chung bind ID từ layout đó rồi nhận extras do TestPart.openPart gửi ở phía hub.
        setContentView(layout());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Intent đến từ TestPart mang testId, attemptId, deadline và draft remote; local draft
        // được gộp sau đó để phục hồi cả lựa chọn mới chưa kịp ghi Firestore.
        testId = getIntent().getIntExtra("testId", -1);
        sectionEndMs = getIntent().getLongExtra("sectionEndMs", 0);
        attemptId = getIntent().getStringExtra("attemptId");
        if (testId <= 0 || attemptId == null || attemptId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy lượt thi", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) {
            finish();
            return;
        }

        localDraft = new ReadingDraft(this, uid, attemptId);
        Bundle draft = getIntent().getBundleExtra("draft");
        if (draft != null) {
            for (String key : draft.keySet()) {
                String value = draft.getString(key);
                if (value != null) answers.put(key, value);
            }
        }
        // Ưu tiên lựa chọn local mới hơn bản sao remote; Bundle chỉ là ảnh chụp trạng thái
        // khi xoay màn hình và được áp dụng cuối cùng nếu có.
        answers.putAll(localDraft.localChoices(part));
        currentIndex = localDraft.position(part);
        if (savedInstanceState != null) {
            Bundle saved = savedInstanceState.getBundle("answers");
            if (saved != null) {
                answers.clear();
                for (String key : saved.keySet()) {
                    String value = saved.getString(key);
                    if (value != null) answers.put(key, value);
                }
            }
            currentIndex = savedInstanceState.getInt("index", currentIndex);
        }

        initViews();
        player = new MockListeningAudioPlayer(this, new MockListeningAudioPlayer.Listener() {
            @Override public void onLoading() {
                if (!isCurrentAudio()) return;
                setAudioStatus("Đang tải audio…", false);
            }

            @Override public void onPrepared() {
                if (!isCurrentAudio()) return;
                setAudioStatus("Audio sẵn sàng, bắt đầu phát…", false);
            }

            @Override public void onPlaying() {
                if (!isCurrentAudio()) return;
                ListeningMockData.Unit unit = units.get(currentIndex);
                // Chỉ đánh dấu sau callback start thành công, không phải lúc bấm Play; từ đây
                // draft khóa nghe lại unit qua điều hướng/lifecycle nhưng vẫn cho sửa đáp án.
                localDraft.markAudioPlayed(part, unitKey(unit));
                audioProgress.setProgress(0);
                setAudioStatus("Đang phát · một lượt nghe", false);
            }

            @Override public void onProgress(int positionMs, int durationMs) {
                if (!isCurrentAudio() || durationMs <= 0) return;
                int percent = (int) Math.max(0, Math.min(100, Math.round(positionMs * 100f / durationMs)));
                audioProgress.setProgress(percent);
            }

            @Override public void onCompleted() {
                if (!isCurrentAudio()) return;
                audioProgress.setProgress(100);
                setAudioStatus("Đã phát hết audio. Bạn vẫn có thể chọn hoặc sửa đáp án.", false);
            }

            @Override public void onError(String message) {
                if (!isCurrentAudio()) return;
                // Lỗi trước khi phát còn có thể retry; lỗi sau onPlaying giữ unit đã dùng và
                // policy ẩn nút retry để không vô tình cấp lượt nghe thứ hai.
                boolean played = currentUnitPlayed();
                if (played) audioProgress.setProgress(100);
                setAudioStatus(ListeningAudioPolicy.failureMessage(message, played),
                        ListeningAudioPolicy.canRetryAfterFailure(played));
            }

            @Override public void onFocusLost() {
                if (!isCurrentAudio()) return;
                boolean played = currentUnitPlayed();
                if (played) audioProgress.setProgress(100);
                setAudioStatus(ListeningAudioPolicy.failureMessage(
                                "Audio bị gián đoạn do mất quyền phát âm thanh. Nhấn Thử lại nếu cần.",
                                played),
                        ListeningAudioPolicy.canRetryAfterFailure(played));
            }
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                confirmExit();
            }
        });
        loadData();
    }

    private void initViews() {
        tvPartTitle = findViewById(R.id.tvPartTitle);
        tvProgress = findViewById(R.id.tvProgress);
        tvTimer = findViewById(R.id.tvTimer);
        tvAudioStatus = findViewById(R.id.tvAudioStatus);
        btnBack = findViewById(R.id.btnBack);
        btnRetryAudio = findViewById(R.id.btnRetryAudio);
        btnRetryImage = findViewById(R.id.btnRetryImage);
        btnRetryLoad = findViewById(R.id.btnRetryLoad);
        tvStateMessage = findViewById(R.id.tvStateMessage);
        btnPrevious = findViewById(R.id.btnPrevious);
        btnNext = findViewById(R.id.btnNext);
        audioProgress = findViewById(R.id.audioProgress);
        loadingSpinner = findViewById(R.id.loadingSpinner);
        ivQuestionImage = findViewById(R.id.ivQuestionImage);
        contentScroll = findViewById(R.id.contentScroll);
        statePanel = findViewById(R.id.statePanel);
        questionContainer = findViewById(R.id.questionContainer);

        tvPartTitle.setText(partTitle(part));
        btnBack.setOnClickListener(v -> confirmExit());
        btnRetryLoad.setOnClickListener(v -> loadData());
        btnRetryAudio.setOnClickListener(v -> retryCurrentAudio());
        btnRetryImage.setOnClickListener(v -> {
            if (handleIfTimeUp()) return;
            if (!locked) renderCurrent();
        });
        btnPrevious.setOnClickListener(v -> move(-1));
        btnNext.setOnClickListener(v -> move(1));
    }

    private String partTitle(int value) {
        switch (value) {
            case 1: return "Part 1 · Listening · Photographs";
            case 2: return "Part 2 · Listening · Question–Response";
            case 3: return "Part 3 · Listening · Conversations";
            default: return "Part 4 · Listening · Short Talks";
        }
    }

    private void confirmExit() {
        if (isFinishing() || isDestroyed()) return;
        if (exitDialog != null && exitDialog.isShowing()) return;
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Thoát Part " + part + "?")
                .setMessage("Tiến độ đã được lưu trên thiết bị. Bạn có thể quay lại Part này trong thời gian làm bài.")
                .setNegativeButton("Ở lại", null)
                .setPositiveButton("Thoát", (d, which) -> {
                    if (localDraft != null) localDraft.rememberPosition(part, currentIndex);
                    finish();
                })
                .create();
        dialog.setOnDismissListener(d -> exitDialog = null);
        exitDialog = dialog;
        dialog.show();
    }

    private void loadData() {
        // P1/P2 đọc document phẳng; P3/P4 đọc parent unit rồi tải collection questions.
        // Token bỏ callback cũ khi người học thử tải lại hoặc Activity đã rời màn.
        if (handleIfTimeUp()) return;
        final int token = ++loadToken;
        releaseAudio();
        loaded = false;
        lastRenderedKey = null;
        units.clear();
        questionOrder.clear();
        showLoadingState();
        if (btnPrevious != null) {
            btnPrevious.setEnabled(false);
            btnNext.setEnabled(false);
        }
        String testName = String.format(Locale.US, "test%02d", testId);
        CollectionReference collection = FirebaseFirestore.getInstance()
                .collection("mock_tests").document(testName)
                .collection(String.format(Locale.US, "part%02d", part));
        collection.get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    if (token != loadToken || isFinishing() || isDestroyed()) return;
                    if (snapshot.isEmpty()) {
                        showLoadError("Đề " + testId + " chưa có dữ liệu Part " + part + ".");
                        return;
                    }
                    if (part <= 2) {
                        loadFlat(snapshot, token);
                    } else {
                        loadGrouped(snapshot, token);
                    }
                })
                .addOnFailureListener(e -> {
                    if (token != loadToken || isFinishing() || isDestroyed()) return;
                    showLoadError("Không tải được đề: " + message(e));
                });
    }

    private void loadFlat(QuerySnapshot snapshot, int token) {
        List<ListeningMockData.Unit> parsed = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            ListeningMockData.Unit unit = ListeningMockData.flatUnit(
                    part, doc.getReference().getPath(), doc.getData());
            if (unit == null) {
                showLoadError("Sai dữ liệu câu " + doc.getId() + ".");
                return;
            }
            parsed.add(unit);
        }
        if (token != loadToken || isFinishing() || isDestroyed()) return;
        finishLoad(ListeningMockData.sortUnits(parsed));
    }

    private void loadGrouped(QuerySnapshot snapshot, int token) {
        // Mỗi parent là một audio; các câu con được tải song song nhưng gắn lại đúng parent
        // trước khi sort/validate để không ghép câu của hai conversation/talk khác nhau.
        final List<DocumentSnapshot> parents = snapshot.getDocuments();
        List<Task<QuerySnapshot>> tasks = new ArrayList<>();
        for (DocumentSnapshot parent : parents) {
            tasks.add(parent.getReference().collection("questions").get(Source.SERVER));
        }
        Tasks.whenAll(tasks)
                .addOnSuccessListener(unused -> {
                    if (token != loadToken || isFinishing() || isDestroyed()) return;
                    List<ListeningMockData.Unit> parsed = new ArrayList<>();
                    for (int i = 0; i < parents.size(); i++) {
                        DocumentSnapshot parent = parents.get(i);
                        QuerySnapshot children = tasks.get(i).getResult();
                        if (children == null) {
                            showLoadError("Thiếu câu hỏi của unit " + parent.getId() + ".");
                            return;
                        }
                        List<ListeningMockData.Item> items = new ArrayList<>();
                        for (DocumentSnapshot child : children.getDocuments()) {
                            ListeningMockData.Item item = ListeningMockData.item(
                                    child.getReference().getPath(), child.getData());
                            if (item == null) {
                                showLoadError("Sai dữ liệu câu " + child.getId() + ".");
                                return;
                            }
                            items.add(item);
                        }
                        ListeningMockData.Unit unit = ListeningMockData.groupedUnit(
                                part, parent.getReference().getPath(), parent.getData(),
                                ListeningMockData.sortItems(items));
                        if (unit == null) {
                            showLoadError("Sai dữ liệu unit " + parent.getId() + ".");
                            return;
                        }
                        parsed.add(unit);
                    }
                    finishLoad(ListeningMockData.sortUnits(parsed));
                })
                .addOnFailureListener(e -> {
                    if (token != loadToken || isFinishing() || isDestroyed()) return;
                    for (int i = 0; i < tasks.size(); i++) {
                        Exception cause = tasks.get(i).getException();
                        if (cause == null) continue;
                        String path = parents.get(i).getReference().collection("questions").getPath();
                        String code = cause instanceof FirebaseFirestoreException
                                ? ((FirebaseFirestoreException) cause).getCode().name() + ": " : "";
                        showLoadError("Không tải được câu hỏi tại " + path + "\n" + code + message(cause));
                        return;
                    }
                    showLoadError("Không tải được câu hỏi: " + message(e));
                });
    }

    private void finishLoad(List<ListeningMockData.Unit> sorted) {
        // Validation chốt cấu trúc/đủ số câu trước khi bật UI; questionOrder ánh xạ path ổn định
        // sang số câu TOEIC kể cả khi nhiều passage có cùng ID câu con.
        if (handleIfTimeUp()) return;
        String error = ListeningMockData.validate(part, sorted);
        if (error != null) {
            showLoadError(error);
            return;
        }
        units.clear();
        units.addAll(sorted);
        questionOrder.clear();
        int order = 0;
        for (ListeningMockData.Unit unit : units) {
            for (ListeningMockData.Item item : unit.questions) {
                questionOrder.put(item.path, ++order);
            }
        }
        loaded = true;
        currentIndex = Math.max(0, Math.min(currentIndex, units.size() - 1));
        showContent();
        renderCurrent();
    }

    private void showLoadingState() {
        statePanel.setVisibility(View.VISIBLE);
        contentScroll.setVisibility(View.GONE);
        loadingSpinner.setVisibility(View.VISIBLE);
        btnRetryLoad.setVisibility(View.GONE);
        tvStateMessage.setText("Đang tải đề…");
    }

    private void showLoadError(String message) {
        loaded = false;
        units.clear();
        questionOrder.clear();
        releaseAudio();
        statePanel.setVisibility(View.VISIBLE);
        contentScroll.setVisibility(View.GONE);
        loadingSpinner.setVisibility(View.GONE);
        tvStateMessage.setText(message);
        btnRetryLoad.setVisibility(View.VISIBLE);
    }

    private void showContent() {
        statePanel.setVisibility(View.GONE);
        contentScroll.setVisibility(View.VISIBLE);
    }

    private static String message(Throwable error) {
        if (error == null) return "Lỗi không xác định";
        return error.getMessage() == null || error.getMessage().isEmpty()
                ? error.getClass().getSimpleName() : error.getMessage();
    }

    private String unitKey(ListeningMockData.Unit unit) {
        // P1/P2 mỗi câu là một unit (dùng full path); P3/P4 dùng unitId.
        return part <= 2 ? unit.path : unit.id;
    }

    private void renderCurrent() {
        // Hiển thị một unit tại index: P1/P2 là một câu, P3/P4 là nhóm ba câu chung audio.
        // Đổi unit sẽ release player cũ; renderToken khiến callback ảnh/audio cũ không cập nhật UI.
        if (handleIfTimeUp()) return;
        int token = ++renderToken;
        releaseAudio();
        btnRetryAudio.setVisibility(View.GONE);
        audioProgress.setProgress(0);
        if (!loaded || units.isEmpty()) return;
        currentIndex = Math.max(0, Math.min(currentIndex, units.size() - 1));
        localDraft.rememberPosition(part, currentIndex);
        final ListeningMockData.Unit unit = units.get(currentIndex);
        final String key = unitKey(unit);
        boolean unitChanged = !key.equals(lastRenderedKey);
        lastRenderedKey = key;

        if (part <= 2) {
            tvProgress.setText("Câu " + (currentIndex + 1) + "/" + units.size());
        } else {
            tvProgress.setText("Unit " + (currentIndex + 1) + "/" + units.size());
        }
        updateNavigation();

        imageReady = false;
        btnRetryImage.setVisibility(View.GONE);
        try {
            Glide.with(this).clear(ivQuestionImage);
        } catch (RuntimeException ignored) {
            // Không có request ảnh đang chạy.
        }
        ivQuestionImage.setImageDrawable(null);
        boolean hasImage = part != 2 && unit.imageUrl != null && !unit.imageUrl.trim().isEmpty();
        if (hasImage) {
            ivQuestionImage.setVisibility(View.VISIBLE);
            loadImage(unit.imageUrl, token, key);
        } else {
            ivQuestionImage.setVisibility(View.GONE);
            imageReady = true;
        }

        // Mốc played được ghi lúc playback thực sự bắt đầu; sau đó không cho replay dù người
        // thi quay lại unit, nhưng vẫn cho sửa lựa chọn trong câu.
        if (localDraft.isAudioPlayed(part, key)) {
            audioProgress.setProgress(100);
            setAudioStatus("Audio đã phát (không nghe lại). Bạn vẫn có thể chọn hoặc sửa đáp án.", false);
        } else if (hasImage) {
            setAudioStatus("Đang tải hình minh họa… audio sẽ tự phát sau khi ảnh sẵn sàng.", false);
        } else {
            setAudioStatus("Đang chuẩn bị audio…", false);
        }

        questionContainer.removeAllViews();
        for (ListeningMockData.Item item : unit.questions) {
            addQuestionBlock(item);
        }
        if (unitChanged) scrollContentToTop();
        maybeStartAudio();
    }

    private void scrollContentToTop() {
        if (contentScroll == null) return;
        contentScroll.post(() -> {
            if (contentScroll != null) contentScroll.scrollTo(0, 0);
        });
    }

    private void loadImage(String url, int token, String unitKey) {
        Glide.with(this).load(url)
                .listener(new RequestListener<Drawable>() {
                    @Override public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                           Target<Drawable> target, boolean isFirstResource) {
                        if (token != renderToken || isFinishing() || isDestroyed()) return false;
                        imageReady = false;
                        btnRetryImage.setVisibility(locked ? View.GONE : View.VISIBLE);
                        if (!localDraft.isAudioPlayed(part, unitKey)) {
                            setAudioStatus("Không tải được hình minh họa. Nhấn thử tải lại ảnh.", false);
                        }
                        return false;
                    }

                    @Override public boolean onResourceReady(Drawable resource, Object model,
                                                             Target<Drawable> target, DataSource dataSource,
                                                             boolean isFirstResource) {
                        if (token != renderToken || isFinishing() || isDestroyed()) return false;
                        imageReady = true;
                        btnRetryImage.setVisibility(View.GONE);
                        maybeStartAudio();
                        return false;
                    }
                })
                .into(ivQuestionImage);
    }

    private void addQuestionBlock(ListeningMockData.Item item) {
        // P1/P2 hiển thị lựa chọn dạng chữ cái theo đề; P3/P4 hiển thị text A–D và từng block
        // mang path riêng để draft không nhầm câu trùng ID trong hai unit.
        View block = getLayoutInflater().inflate(
                R.layout.item_listening_mock_question, questionContainer, false);
        int order = questionOrder.containsKey(item.path) ? questionOrder.get(item.path) : 0;
        TextView tvNumber = block.findViewById(R.id.tvQuestionNumber);
        tvNumber.setText("Câu " + order + "/" + AttemptProgress.total(part));

        ImageButton flag = block.findViewById(R.id.btnFlagQuestion);
        updateFlagIcon(flag, localDraft.isFlagged(part, item.path));
        flag.setOnClickListener(v -> {
            if (handleIfTimeUp() || locked) return;
            localDraft.toggleFlag(part, item.path, order);
            updateFlagIcon(flag, localDraft.isFlagged(part, item.path));
        });

        TextView tvQuestion = block.findViewById(R.id.tvQuestion);
        if (part <= 2 || item.question == null || item.question.trim().isEmpty()) {
            tvQuestion.setVisibility(View.GONE);
        } else {
            tvQuestion.setText(item.question);
        }

        TextView tvA = block.findViewById(R.id.tvAnswerA);
        TextView tvB = block.findViewById(R.id.tvAnswerB);
        TextView tvC = block.findViewById(R.id.tvAnswerC);
        TextView tvD = block.findViewById(R.id.tvAnswerD);
        if (part == 2) {
            // Part 2 chỉ hiện lựa chọn A/B/C, không hiện nội dung chữ.
            tvA.setVisibility(View.GONE);
            tvB.setVisibility(View.GONE);
            tvC.setVisibility(View.GONE);
            tvD.setVisibility(View.GONE);
            block.findViewById(R.id.optionD).setVisibility(View.GONE);
        } else if (part == 1) {
            // Part 1 chỉ hiện ký hiệu A/B/C/D dưới hình, không hiện nội dung đáp án.
            tvA.setVisibility(View.GONE);
            tvB.setVisibility(View.GONE);
            tvC.setVisibility(View.GONE);
            tvD.setVisibility(View.GONE);
        } else {
            tvA.setText(item.optionA);
            tvB.setText(item.optionB);
            tvC.setText(item.optionC);
            tvD.setText(item.optionD);
        }

        bindOption(block, R.id.optionA, item.path, "A");
        bindOption(block, R.id.optionB, item.path, "B");
        bindOption(block, R.id.optionC, item.path, "C");
        if (part != 2) bindOption(block, R.id.optionD, item.path, "D");
        showSelection(block, answers.get(item.path));
        questionContainer.addView(block);
    }

    private void bindOption(View block, int optionId, String path, String choice) {
        block.findViewById(optionId).setOnClickListener(v -> {
            if (handleIfTimeUp() || locked) return;
            answers.put(path, choice);
            localDraft.choose(part, path, choice);
            showSelection(block, choice);
        });
    }

    private void showSelection(View block, String choice) {
        ((RadioButton) block.findViewById(R.id.rbA)).setChecked("A".equals(choice));
        ((RadioButton) block.findViewById(R.id.rbB)).setChecked("B".equals(choice));
        ((RadioButton) block.findViewById(R.id.rbC)).setChecked("C".equals(choice));
        ((RadioButton) block.findViewById(R.id.rbD)).setChecked("D".equals(choice));
    }

    private void updateFlagIcon(ImageButton button, boolean flagged) {
        button.setImageResource(flagged ? R.drawable.ic_question_flagged : R.drawable.ic_question_flag);
        button.setContentDescription(getString(
                flagged ? R.string.unflag_question : R.string.flag_question));
    }

    private void updateNavigation() {
        boolean hasPrevious = currentIndex > 0;
        boolean hasNext = currentIndex < units.size() - 1;
        btnPrevious.setEnabled(hasPrevious && !locked);
        btnPrevious.setAlpha(hasPrevious && !locked ? 1f : 0.5f);
        btnNext.setText(hasNext ? getString(R.string.next) : "Về danh sách");
        btnNext.setEnabled(!locked);
        btnNext.setAlpha(!locked ? 1f : 0.5f);
    }

    private void move(int delta) {
        // Previous/Next đi theo unit (không theo câu con trong P3/P4); qua cuối Part quay lại
        // hub để người học chọn section tiếp theo hoặc nộp toàn bộ bài.
        if (handleIfTimeUp()) return;
        if (locked || !loaded || units.isEmpty()) return;
        int next = currentIndex + delta;
        if (next == units.size()) {
            confirmExit();
            return;
        }
        if (next < 0 || next >= units.size()) return;
        currentIndex = next;
        localDraft.rememberPosition(part, currentIndex);
        renderCurrent();
    }

    private void setAudioStatus(String text, boolean retryVisible) {
        tvAudioStatus.setText(text);
        boolean showRetry = retryVisible && !locked && !currentUnitPlayed();
        btnRetryAudio.setVisibility(showRetry ? View.VISIBLE : View.GONE);
    }

    private boolean currentUnitPlayed() {
        if (localDraft == null || units.isEmpty()) return false;
        int index = Math.max(0, Math.min(currentIndex, units.size() - 1));
        return localDraft.isAudioPlayed(part, unitKey(units.get(index)));
    }

    private boolean isCurrentAudio() {
        return started && !locked && audioRenderToken == renderToken && !units.isEmpty();
    }

    private void maybeStartAudio() {
        if (handleIfTimeUp()) return;
        if (!loaded || locked || !started || units.isEmpty() || !imageReady) return;
        ListeningMockData.Unit unit = units.get(currentIndex);
        String key = unitKey(unit);
        if (localDraft.isAudioPlayed(part, key)) {
            audioProgress.setProgress(100);
            setAudioStatus("Audio đã phát (không nghe lại). Bạn vẫn có thể chọn hoặc sửa đáp án.", false);
            return;
        }
        startAudio(unit);
    }

    private void retryCurrentAudio() {
        if (handleIfTimeUp()) return;
        if (!loaded || locked || !started || units.isEmpty()) return;
        if (!currentUnitPlayed()) {
            startAudio(units.get(currentIndex));
            return;
        }
        audioProgress.setProgress(100);
        setAudioStatus(ListeningAudioPolicy.INTERRUPTED_LOCKED_MESSAGE, false);
    }

    private void startAudio(ListeningMockData.Unit unit) {
        if (handleIfTimeUp()) return;
        if (unit == null || unit.audioUrl == null || unit.audioUrl.isEmpty()) return;
        boolean played = localDraft != null
                && localDraft.isAudioPlayed(part, unitKey(unit));
        if (!ListeningAudioPolicy.canStartAudio(played)) {
            audioProgress.setProgress(100);
            setAudioStatus(ListeningAudioPolicy.INTERRUPTED_LOCKED_MESSAGE, false);
            return;
        }
        audioRenderToken = renderToken;
        audioProgress.setProgress(0);
        setAudioStatus("Đang tải audio…", false);
        player.play(unit.audioUrl);
    }

    private void releaseAudio() {
        audioRenderToken = -1;
        if (player != null) player.release();
    }

    private long remainingTime() {
        if (sectionEndMs <= 0) return 0;
        return Math.max(0, sectionEndMs - System.currentTimeMillis());
    }

    /** Chặn hành động sau deadline: hết giờ thì kết thúc màn và trả về true. */
    private boolean handleIfTimeUp() {
        // Mọi thao tác gọi guard này trước khi sửa đáp án/phát audio/đổi câu; deadline trong
        // Intent là nguồn chặn tức thời, snapshot listener ở hub còn phát hiện lượt thi kết thúc.
        if (remainingTime() <= 0) {
            timeUp();
            return true;
        }
        return false;
    }

    private static String formatTime(long millis) {
        long seconds = Math.max(0, (millis + 999) / 1000);
        return String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60);
    }

    private void timeUp() {
        if (locked || isFinishing() || isDestroyed()) return;
        // Hết deadline đóng section, dừng audio và trả người học về hub; đáp án/cờ vẫn nằm local
        // để phần nộp chung có thể đọc lại.
        locked = true;
        releaseAudio();
        if (localDraft != null) localDraft.rememberPosition(part, currentIndex);
        btnPrevious.setEnabled(false);
        btnNext.setEnabled(false);
        btnRetryAudio.setVisibility(View.GONE);
        btnRetryImage.setVisibility(View.GONE);
        Toast.makeText(this, R.string.listening_time_up, Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        Bundle saved = new Bundle();
        for (Map.Entry<String, String> entry : answers.entrySet()) {
            saved.putString(entry.getKey(), entry.getValue());
        }
        outState.putBundle("answers", saved);
        outState.putInt("index", currentIndex);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (testId <= 0 || attemptId == null || uid == null || isFinishing()) return;
        started = true;
        // Theo dõi đúng attempt để nếu lượt bị nộp/kết thúc ở nơi khác, màn Listening tự khóa.
        sectionListener = FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("mock_test_results").document(attemptId)
                .addSnapshotListener((doc, error) -> {
                    if (doc == null || doc.getMetadata().isFromCache()
                            || isFinishing() || isDestroyed()) return;
                    Long end = doc.getLong("listeningEndMs");
                    if (!"in_progress".equals(doc.getString("status"))
                            || end == null || end != sectionEndMs) {
                        sectionEndMs = 0;
                        locked = true;
                        releaseAudio();
                        Toast.makeText(this, "Phần Listening đã kết thúc.", Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
        long remaining = remainingTime();
        tvTimer.setText(formatTime(remaining));
        if (remaining <= 0) {
            timeUp();
            return;
        }
        countdown = new CountDownTimer(remaining, 1000) {
            @Override public void onTick(long millisUntilFinished) {
                tvTimer.setText(formatTime(millisUntilFinished));
            }

            @Override public void onFinish() {
                tvTimer.setText("00:00");
                timeUp();
            }
        }.start();
        if (loaded) renderCurrent();
    }

    @Override
    protected void onPause() {
        if (localDraft != null) localDraft.rememberPosition(part, currentIndex);
        super.onPause();
    }

    @Override
    protected void onStop() {
        started = false;
        dismissExitDialog();
        if (sectionListener != null) {
            sectionListener.remove();
            sectionListener = null;
        }
        if (countdown != null) {
            countdown.cancel();
            countdown = null;
        }
        renderToken++;
        releaseAudio();
        if (localDraft != null) localDraft.rememberPosition(part, currentIndex);
        super.onStop();
    }

    private void dismissExitDialog() {
        if (exitDialog != null) {
            if (exitDialog.isShowing()) exitDialog.dismiss();
            exitDialog = null;
        }
    }

    @Override
    protected void onDestroy() {
        releaseAudio();
        dismissExitDialog();
        if (ivQuestionImage != null) {
            Glide.with(getApplicationContext()).clear(ivQuestionImage);
        }
        super.onDestroy();
    }
}
