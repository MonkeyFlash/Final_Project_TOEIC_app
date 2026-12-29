package com.example.finalproject.listening;

import android.content.pm.ApplicationInfo;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import android.graphics.drawable.Drawable;
import com.example.finalproject.R;

import java.io.IOException;
import org.json.JSONException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Mock Listening độc lập: nạp các window theo cấu hình, phát mỗi unit một lần và chấm khi
 * audio cuối kết thúc. Checkpoint chỉ dùng cho full draft debug; luồng này không dùng deadline
 * hay bản nháp của màn Listening trong Thi thử.
 */
public class ListeningMock extends AppCompatActivity {
    public static final String EXTRA_FULL_DRAFT = "fullListeningMockDraft";
    private List<ListeningMockWindow> windows = ListeningMockWindow.SAMPLE;
    private ListeningMockCheckpoint checkpoint;
    private boolean fullDraft;
    private final List<RadioGroup> choices = new ArrayList<>();
    private final List<List<String>> answers = new ArrayList<>();
    private List<ListeningSession> units;
    private ListeningAudioPlayer player;
    private ToneGenerator tone;
    private LinearLayout body, actions;
    private TextView heading, progress, status;
    private Button start;
    private ScrollView scroll;
    private int unitIndex, duration, loadGeneration, activeQuestion = -1;
    private boolean running, imageReady, playing;
    private int[] result;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_listening_mock);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.mockRoot), (root, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            root.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        // Chỉ bản debug mới nhận full draft để QA; bản sample vẫn là lựa chọn mặc định.
        fullDraft = getIntent().getBooleanExtra(EXTRA_FULL_DRAFT, false)
                && (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (fullDraft) checkpoint = new ListeningMockCheckpoint(this);
        body = findViewById(R.id.mockBody);
        actions = findViewById(R.id.mockActions);
        heading = findViewById(R.id.mockHeading);
        progress = findViewById(R.id.mockProgress);
        status = findViewById(R.id.mockStatus);
        start = findViewById(R.id.mockStart);
        scroll = findViewById(R.id.mockScroll);
        findViewById(R.id.mockVolume).setOnClickListener(view -> checkVolume());
        start.setOnClickListener(view -> load());
        if (state != null) result = state.getIntArray("mockResult");
        if (result != null) showResult();
        else showSetup(state != null && state.getBoolean("mockRunning")
                ? getString(R.string.listening_mock_interrupted) : "");
    }

    private void showSetup(String message) {
        heading.setText(R.string.listening_mock_title);
        progress.setText(fullDraft ? R.string.listening_mock_full_draft : R.string.listening_mock_sample);
        body.removeAllViews();
        body.setVisibility(View.VISIBLE);
        body.addView(text(getString(fullDraft ? R.string.listening_mock_full_rules
                : R.string.listening_mock_rules), 17));
        actions.setVisibility(View.VISIBLE);
        findViewById(R.id.mockVolume).setVisibility(View.VISIBLE);
        start.setText(checkpoint != null && checkpoint.hasSaved()
                ? R.string.listening_mock_continue : R.string.listening_mock_start);
        start.setEnabled(true);
        status.setText(message);
    }

    private void checkVolume() {
        try {
            if (tone == null) tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 55);
            tone.startTone(ToneGenerator.TONE_PROP_BEEP, 500);
            status.setText(R.string.listening_mock_volume_hint);
        } catch (RuntimeException error) {
            status.setText(R.string.listening_mock_volume_error);
        }
    }

    private void load() {
        // Nếu đang ở kết quả, nút chính dọn checkpoint rồi quay lại setup; nếu bắt đầu,
        // tải dữ liệu window và phục hồi đáp án từ checkpoint (khi đang chạy full draft).
        if (result != null) {
            if (checkpoint != null && !checkpoint.clear()) {
                status.setText(R.string.listening_mock_save_error);
                return;
            }
            result = null;
            showSetup("");
            return;
        }
        if (tone != null) tone.stopTone();
        start.setEnabled(false);
        status.setText(R.string.listening_mock_loading);
        if (fullDraft) {
            try {
                windows = ListeningMockDefinition.readFullDraft(this);
            } catch (IOException | JSONException error) {
                showSetup(getString(R.string.listening_mock_bad_definition));
                return;
            }
        }
        int generation = ++loadGeneration;
        new ListeningRepository().loadMock(windows, new ListeningRepository.MockCallback() {
            @Override public void loaded(List<ListeningSession> sample) {
                if (generation != loadGeneration || isDestroyed() || isFinishing() || !getLifecycle().getCurrentState()
                        .isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return;
                units = sample;
                answers.clear();
                unitIndex = 0;
                if (checkpoint == null) {
                    for (ListeningSession unit : units) {
                        answers.add(new ArrayList<>(Collections.nCopies(unit.questions.size(), "")));
                    }
                } else {
                    try {
                        ListeningMockCheckpoint.State restored = checkpoint.restore(units);
                        unitIndex = restored.nextUnit;
                        answers.addAll(restored.answers);
                        if (unitIndex == units.size()) {
                            result = score();
                            showResult();
                            return;
                        }
                    } catch (JSONException error) {
                        checkpoint.clear();
                        showSetup(getString(R.string.listening_mock_bad_checkpoint));
                        return;
                    }
                }
                running = true;
                actions.setVisibility(View.GONE);
                openUnit();
            }

            @Override public void failed(String message) {
                if (generation == loadGeneration && !isDestroyed() && !isFinishing()) showSetup(message);
            }
        });
    }

    private void openUnit() {
        // Một unit là một ảnh/audio và một hoặc ba câu tùy Part; P3–P4 dựng cùng nhóm câu,
        // nhưng chỉ bật lựa chọn của câu mà vị trí audio đang phát tới.
        ListeningSession unit = units.get(unitIndex);
        ListeningMockWindow window = windows.get(unitIndex);
        int openedIndex = unitIndex;
        duration = 0;
        imageReady = unit.imageUrl == null || unit.imageUrl.isEmpty();
        playing = false;
        activeQuestion = -1;
        choices.clear();
        body.setVisibility(View.INVISIBLE);
        body.removeAllViews();
        scroll.scrollTo(0, 0);
        heading.setText(ListeningIntro.partName(unit.part));
        updateProgress(unit);
        status.setText(R.string.listening_mock_loading);

        if (!imageReady) {
            ImageView photo = new ImageView(this);
            photo.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(168)));
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            photo.setContentDescription(getString(R.string.listening_mock_picture));
            body.addView(photo);
            Glide.with(this).load(unit.imageUrl).listener(new RequestListener<Drawable>() {
                @Override public boolean onLoadFailed(GlideException error, Object model,
                                                       Target<Drawable> target, boolean first) {
                    if (running && unitIndex == openedIndex) {
                        body.post(() -> {
                            if (running && unitIndex == openedIndex) interrupt(R.string.listening_mock_image_error);
                        });
                    }
                    return false;
                }

                @Override public boolean onResourceReady(Drawable image, Object model, Target<Drawable> target,
                                                          DataSource source, boolean first) {
                    if (running && unitIndex == openedIndex) {
                        imageReady = true;
                        body.post(() -> {
                            if (running && unitIndex == openedIndex) startAudio();
                        });
                    }
                    return false;
                }
            }).into(photo);
        }

        for (int i = 0; i < unit.questions.size(); i++) addQuestion(unit, i);
        player = new ListeningAudioPlayer(this, new ListeningAudioPlayer.Listener() {
            @Override public void state(String message, boolean ready, boolean isPlaying, boolean error) {
                if (!running || unitIndex != openedIndex) return;
                if (error) {
                    interrupt(R.string.listening_mock_audio_error);
                } else if (isPlaying) {
                    status.setText(R.string.listening_mock_playing);
                }
            }

            @Override public void progress(int position, int length) {
                if (!running || unitIndex != openedIndex) return;
                if (!window.matchesDuration(length)) {
                    interrupt(R.string.listening_mock_audio_changed);
                    return;
                }
                duration = length;
                startAudio();
                if (playing) updateActive(window.activeQuestion(position, length), unit);
            }

            @Override public void focusLost() {
                if (running && unitIndex == openedIndex && playing) interrupt(R.string.listening_mock_interrupted);
            }

            @Override public void completed() {
                if (!running || unitIndex != openedIndex) return;
                player.release();
                if (++unitIndex == units.size()) {
                    running = false;
                    result = score();
                    showResult();
                } else openUnit();
            }
        });
        player.prepare(unit.audioUrl, 0, 1f);
    }

    private void startAudio() {
        // Chờ ảnh và duration hợp lệ trước khi lộ câu hỏi; checkpoint ghi mốc unit kế tiếp
        // để lần tiếp tục không phát lại đoạn đã nghe.
        if (playing || player == null || duration == 0 || !imageReady) return;
        playing = true;
        body.setVisibility(View.VISIBLE);
        if (!player.playOnce()) {
            interrupt(R.string.listening_mock_audio_error);
        } else if (checkpoint != null && !checkpoint.save(unitIndex + 1, answers)) {
            interrupt(R.string.listening_mock_save_error);
        }
    }

    private void addQuestion(ListeningSession unit, int questionIndex) {
        // P1/P2 chỉ chọn ký hiệu A–D/A–C; P3/P4 cần hiện text lựa chọn trong nhóm passage.
        ListeningSubQuestion question = unit.questions.get(questionIndex);
        String prompt = unit.part >= 3 ? question.question : getString(unit.part == 1
                ? R.string.listening_mock_photo_instruction : R.string.listening_mock_response_instruction);
        TextView title = text(getString(R.string.listening_mock_prompt, question.questionNumber, prompt), 16);
        title.setPadding(0, dp(14), 0, dp(4));
        body.addView(title);
        RadioGroup options = new RadioGroup(this);
        options.setOrientation(unit.part < 3 ? RadioGroup.HORIZONTAL : RadioGroup.VERTICAL);
        choices.add(options);
        body.addView(options);
        int optionCount = unit.part == 2 ? 3 : 4;
        for (int i = 0; i < optionCount; i++) {
            String letter = String.valueOf((char) ('A' + i));
            RadioButton option = new RadioButton(this);
            option.setId(View.generateViewId());
            option.setText(unit.part < 3 ? letter : letter + "  " + question.option(i));
            option.setTextColor(ContextCompat.getColorStateList(this, R.color.listening_field_text));
            option.setButtonTintList(ContextCompat.getColorStateList(this, R.color.listening_choice));
            option.setMinHeight(dp(46));
            option.setEnabled(false);
            options.addView(option, new RadioGroup.LayoutParams(unit.part < 3 ? 0 : -1, -2,
                    unit.part < 3 ? 1 : 0));
            option.setOnClickListener(view -> {
                ListeningMockWindow window = windows.get(unitIndex);
                if (running && playing && window.activeQuestion(player.position(), duration) == questionIndex) {
                    String old = answers.get(unitIndex).set(questionIndex, letter);
                    if (checkpoint != null && !checkpoint.save(unitIndex + 1, answers)) {
                        answers.get(unitIndex).set(questionIndex, old);
                        interrupt(R.string.listening_mock_save_error);
                        return;
                    }
                }
                restoreChoices(options, answers.get(unitIndex).get(questionIndex));
            });
        }
    }

    private void restoreChoices(RadioGroup options, String selected) {
        if (selected.isEmpty()) options.clearCheck();
        else options.check(options.getChildAt(selected.charAt(0) - 'A').getId());
    }

    private void updateActive(int next, ListeningSession unit) {
        // Timestamp audio điều khiển câu đang mở; các nhóm khác khóa để không chọn đáp án
        // trước khi phần tương ứng trong đoạn nghe xuất hiện.
        if (activeQuestion == next) return;
        activeQuestion = next;
        for (int q = 0; q < choices.size(); q++) {
            RadioGroup group = choices.get(q);
            for (int i = 0; i < group.getChildCount(); i++) group.getChildAt(i).setEnabled(next == q);
        }
        updateProgress(unit);
        if (next > 0) {
            View current = choices.get(next);
            scroll.smoothScrollTo(0, Math.max(0, current.getTop() - dp(72)));
        }
    }

    private void updateProgress(ListeningSession unit) {
        int completed = 0, total = 0;
        for (int i = 0; i < units.size(); i++) {
            int questions = units.get(i).questions.size();
            total += questions;
            if (i < unitIndex) completed += questions;
        }
        progress.setText(getString(R.string.listening_mock_progress,
                completed + 1 + Math.max(0, activeQuestion), total,
                unit.questions.get(Math.max(0, activeQuestion)).questionNumber));
    }

    private int[] score() {
        // Ba ô đầu là tổng toàn bài; các nhóm ba ô sau lưu đúng/sai/bỏ trống cho từng Part.
        int[] totals = new int[15];
        for (int i = 0; i < units.size(); i++) {
            int[] part = units.get(i).score(answers.get(i));
            for (int j = 0; j < part.length; j++) {
                totals[j] += part[j];
                totals[units.get(i).part * 3 + j] += part[j];
            }
        }
        return totals;
    }

    private void showResult() {
        heading.setText(fullDraft ? R.string.listening_mock_full_result : R.string.listening_mock_result);
        progress.setText(fullDraft ? R.string.listening_mock_full_draft : R.string.listening_mock_sample);
        body.removeAllViews();
        scroll.scrollTo(0, 0);
        body.addView(text(getString(R.string.listening_mock_raw, result[0],
                result[0] + result[1] + result[2]), 27));
        for (int part = 1; part <= 4; part++) {
            int offset = part * 3;
            body.addView(text(getString(R.string.listening_mock_part_score, part,
                    result[offset], result[offset + 1], result[offset + 2]), 16));
        }
        status.setText("");
        actions.setVisibility(View.VISIBLE);
        findViewById(R.id.mockVolume).setVisibility(View.GONE);
        start.setText(R.string.listening_mock_restart);
        start.setEnabled(true);
    }

    private void interrupt(int message) {
        // Lỗi audio/ảnh/focus kết thúc mock độc lập và đưa về setup; không nộp một lượt thi.
        running = false;
        playing = false;
        if (player != null) player.release();
        showSetup(getString(message));
    }

    private TextView text(String label, int size) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextSize(size);
        view.setTextColor(getColor(R.color.listening_text));
        view.setPadding(0, dp(8), 0, dp(8));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("mockRunning", running);
        state.putIntArray("mockResult", result);
        super.onSaveInstanceState(state);
    }

    @Override protected void onStop() {
        loadGeneration++;
        if (running) interrupt(R.string.listening_mock_interrupted);
        if (tone != null) { tone.release(); tone = null; }
        if (result == null) start.setEnabled(true);
        super.onStop();
    }
}
