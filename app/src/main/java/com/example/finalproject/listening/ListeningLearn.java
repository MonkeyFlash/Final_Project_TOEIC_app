package com.example.finalproject.listening;

import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.SeekBar;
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

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Màn làm và xem lại một snapshot Luyện Listening. Intent/Bundle cung cấp snapshot ID,
 * đáp án, câu hiện tại và cờ replay; câu trả lời cùng trạng thái audio/đếm giờ được giữ
 * theo unit để ba câu Part 3–4 luôn dùng chung passage và tiến độ phát.
 */
public class ListeningLearn extends AppCompatActivity {
    private static final int READ_MS = 10_000;
    private final Handler clock = new Handler(Looper.getMainLooper());
    private ListeningAttempt attempt;
    private String attemptId;
    private ArrayList<String> answers;
    private int index;
    private int breakTarget = -1;
    private int[] positions;
    private int[] readingLeft;
    private boolean[] started;
    private boolean[] completed;
    private boolean[] positionLost;
    private long readingDeadline;
    private long startedAt;
    private boolean active;
    private boolean review;
    private boolean replayAllowed;
    private boolean ready;
    private boolean imageReady, imageFailed;
    private int imageRequest;
    private boolean playing;
    private boolean resumePlayback;
    private boolean startingPlayback;
    private boolean submitted;
    private boolean transcriptOpen;
    private boolean translationOpen;
    private float speed = 1f;
    private float swipeX, swipeY;
    private boolean swipeCandidate;
    private String playerMessage;
    private ListeningAudioPlayer audio;
    private TextView play, audioStatus, audioTime, listenNow;
    private SeekBar seek;
    private final int[] optionIds = {R.id.optionA, R.id.optionB, R.id.optionC, R.id.optionD};
    private final int[] radioIds = {R.id.rbA, R.id.rbB, R.id.rbC, R.id.rbD};
    private final int[] textIds = {R.id.tvAnswerA, R.id.tvAnswerB, R.id.tvAnswerC, R.id.tvAnswerD};
    private final Runnable tick = this::updateReading;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Khi khôi phục Activity, dùng Bundle đã lưu thay vì Intent ban đầu để giữ tiến độ mới nhất.
        Bundle input = state == null ? getIntent().getExtras() : state;
        // Ưu tiên Bundle khi Activity được dựng lại; nếu không có thì đọc snapshot từ Intent.
        attempt = ListeningAttempt.read(this, input);
        if (attempt == null || !attempt.isValid()) {
            Toast.makeText(this, getString(R.string.listening_restore_attempt_failed), Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        attemptId = input.getString(ListeningAttempt.EXTRA_ID);
        // Mỗi phần tử ứng với một câu hỏi đã bung phẳng từ các unit; thiếu/sai kích thước
        // thì khởi tạo câu trống để không gắn nhầm đáp án vào unit kế tiếp.
        answers = input.getStringArrayList("answers");
        if (answers == null || answers.size() != attempt.questionCount()) {
            answers = new ArrayList<>();
            for (int i = 0; i < attempt.questionCount(); i++) answers.add("");
        }
        index = Math.max(0, Math.min(input.getInt("index"), attempt.questionCount() - 1));
        breakTarget = input.getInt("breakTarget", -1);
        review = input.getBoolean("review");
        replayAllowed = review || input.getBoolean(ListeningIntro.EXTRA_REPLAY, true);
        speed = input.getFloat("speed", 1f);
        // Các mảng trạng thái có một ô cho mỗi audio/unit, không phải mỗi câu hỏi.
        int units = attempt.unitCount();
        positions = input.getIntArray("positions");
        started = input.getBooleanArray("started");
        completed = input.getBooleanArray("completed");
        positionLost = input.getBooleanArray("positionLost");
        readingLeft = input.getIntArray("readingLeft");
        if (positions == null) positions = new int[units];
        if (started == null) started = new boolean[units];
        if (completed == null) completed = new boolean[units];
        if (positionLost == null) positionLost = new boolean[units];
        if (readingLeft == null) {
            readingLeft = new int[units];
            if (!review) {
                for (int i = 0; i < units; i++) {
                    if (attempt.unit(i).part >= 3) readingLeft[i] = READ_MS;
                }
            }
        }
        startedAt = input.getLong("startedAt", SystemClock.elapsedRealtime());
        resumePlayback = input.getBoolean("resumePlayback");
        transcriptOpen = input.getBoolean("transcriptOpen");
        translationOpen = input.getBoolean("translationOpen");
        setupViews();
        if (breakTarget < 0) displayImage();
        displayQuestion();
        renderBreak();
    }

    // Nối điều khiển màn hình với đáp án, player và điều hướng; review khóa chọn đáp án,
    // còn replayAllowed quyết định seek/replay trong lúc làm chứ không thay đổi đáp án.
    private void setupViews() {
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.listening_activity_learn);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        play = findViewById(R.id.btnPlayAudio);
        audioStatus = findViewById(R.id.tvAudioStatus);
        audioTime = findViewById(R.id.tvAudioTime);
        listenNow = findViewById(R.id.btnListenNow);
        seek = findViewById(R.id.seekAudio);
        audio = new ListeningAudioPlayer(this, true, new ListeningAudioPlayer.Listener() {
            public void state(String message, boolean isReady, boolean isPlaying, boolean error) {
                if (error && playing && !review) resumePlayback = true;
                if (error && started[unit()] && !replayAllowed && audio.position() <= 0) {
                    positionLost[unit()] = true;
                }
                playerMessage = message;
                ready = isReady;
                playing = isPlaying;
                if (playing) {
                    started[unit()] = true;
                    completed[unit()] = false;
                }
                findViewById(R.id.btnRetryAudio).setVisibility(error && !positionLost[unit()]
                        ? View.VISIBLE : View.GONE);
                renderPlayback();
                if (ready && !playing && !error && (resumePlayback || !started[unit()])) {
                    maybeAutoplay();
                }
            }

            public void progress(int position, int duration) {
                seek.setMax(duration);
                seek.setProgress(position);
                audioTime.setText(getString(R.string.listening_audio_time, formatTime(position), formatTime(duration)));
            }

            public void completed() {
                completed[unit()] = true;
                positions[unit()] = 0;
                renderPlayback();
            }
        });
        listenNow.setOnClickListener(v -> finishReading());
        play.setOnClickListener(v -> {
            if (canPlay()) audio.toggle();
        });
        findViewById(R.id.btnReviewPlayAudio).setOnClickListener(v -> {
            if (review && canPlay()) audio.replay();
        });
        findViewById(R.id.btnReplay).setVisibility(replayAllowed ? View.VISIBLE : View.GONE);
        findViewById(R.id.listeningReplayControls).setVisibility(replayAllowed || review ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnReplay).setOnClickListener(v -> {
            if (canPlay() && replayAllowed) audio.replay();
        });
        findViewById(R.id.btnRetryAudio).setOnClickListener(v -> {
            rememberPosition();
            prepareAudio();
        });
        findViewById(R.id.btnRetryImage).setOnClickListener(v -> displayImage());
        findViewById(R.id.btnSpeed).setVisibility(review ? View.VISIBLE : View.GONE);
        findViewById(R.id.btnSpeed).setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.listening_playback_speed).setItems(R.array.listening_speeds,
                        (dialog, which) -> {
                            speed = new float[]{0.75f, 1f, 1.25f, 1.5f}[which];
                            audio.setSpeed(speed);
                            updateSpeed();
                        }).show());
        updateSpeed();
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser && replayAllowed && canPlay()) {
                    completed[unit()] = false;
                    audio.seek(progress);
                }
            }
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
        });
        for (int i = 0; i < optionIds.length; i++) {
            final String letter = String.valueOf((char) ('A' + i));
            findViewById(optionIds[i]).setOnClickListener(v -> {
                if (!review) {
                    answers.set(index, letter);
                    displayQuestion();
                }
            });
        }
        findViewById(R.id.btnContinueListeningPart).setOnClickListener(v -> {
            if (breakTarget >= 0) moveTo(breakTarget);
        });
        findViewById(R.id.btnListeningPrevious).setOnClickListener(v -> navigate(-1));
        findViewById(R.id.btnListeningNext).setOnClickListener(v -> {
            if (!review && adjacent(1) < 0) confirmSubmit();
            else navigate(1);
        });
        findViewById(R.id.btnSubmit).setOnClickListener(v -> confirmSubmit());
        findViewById(R.id.btnBack).setOnClickListener(v -> leave());
        findViewById(R.id.btnBack).setContentDescription(getString(review
                ? R.string.listening_back_to_results : R.string.listening_back));
        findViewById(R.id.btnTranscript).setOnClickListener(v -> {
            transcriptOpen = !transcriptOpen;
            displayReview();
        });
        findViewById(R.id.btnTranslation).setOnClickListener(v -> {
            translationOpen = !translationOpen;
            displayReview();
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { leave(); }
        });
    }

    // P3–P4 có ba câu dùng chung một audio; trạng thái phát và thời gian đọc lưu theo nhóm này.
    private int unit() { return attempt.unitIndex(index); }
    private int currentPart() { return attempt.unit(unit()).part; }

    private boolean canPlay() {
        // Chỉ phát khi unit đã sẵn sàng: Part 1 cần ảnh trước, Part 3–4 cần hết thời gian đọc,
        // và lượt bị khóa replay không cho phát lại sau khi audio đã chạy hết.
        return breakTarget < 0 && ready && (currentPart() != 1 || imageReady)
                && readingLeft[unit()] == 0 && (replayAllowed || !completed[unit()]);
    }

    private void renderPlayback() {
        boolean reading = readingLeft[unit()] > 0;
        listenNow.setVisibility(reading ? View.VISIBLE : View.GONE);
        play.setText(playing ? "Ⅱ" : "▶");
        play.setContentDescription(playing ? getString(R.string.listening_pause_audio) : getString(R.string.listening_play_audio));
        play.setEnabled(canPlay());
        View reviewPlay = findViewById(R.id.btnReviewPlayAudio);
        reviewPlay.setVisibility(review ? View.VISIBLE : View.GONE);
        reviewPlay.setEnabled(canPlay());
        seek.setEnabled(canPlay() && replayAllowed);
        findViewById(R.id.btnReplay).setEnabled(canPlay() && replayAllowed);
        findViewById(R.id.btnSpeed).setEnabled(ready);
        String message = playerMessage;
        if (currentPart() == 1 && !imageReady) {
            message = imageFailed ? getString(R.string.listening_image_failed) : getString(R.string.listening_image_loading);
        }
        if (reading) message = getString(R.string.listening_read_first, (readingLeft[unit()] + 999) / 1000);
        if (completed[unit()] && !replayAllowed) message = getString(R.string.listening_passage_finished);
        if (positionLost[unit()]) message = getString(R.string.listening_position_lost);
        audioStatus.setText(message);
    }

    private void maybeAutoplay() {
        // A newly prepared unit always waits for the learner to press Play. Only
        // resume audio that the learner had already started before an interruption.
        if (!active || submitted || review || !canPlay() || playing || startingPlayback
                || !resumePlayback) return;
        startingPlayback = true;
        if (audio.playOnce()) resumePlayback = false;
        startingPlayback = false;
    }

    private void updateReading() {
        if (!active || readingDeadline == 0) return;
        readingLeft[unit()] = (int) Math.max(0, readingDeadline - SystemClock.elapsedRealtime());
        if (readingLeft[unit()] == 0) finishReading();
        else {
            renderPlayback();
            clock.postDelayed(tick, 200);
        }
    }

    private void finishReading() {
        clock.removeCallbacks(tick);
        readingDeadline = 0;
        readingLeft[unit()] = 0;
        renderPlayback();
        maybeAutoplay();
    }

    private void startReadingClock() {
        if (readingLeft[unit()] <= 0) return;
        readingDeadline = SystemClock.elapsedRealtime() + readingLeft[unit()];
        clock.post(tick);
    }

    private void rememberReading() {
        if (readingDeadline != 0) {
            readingLeft[unit()] = (int) Math.max(0, readingDeadline - SystemClock.elapsedRealtime());
            readingDeadline = 0;
        }
        clock.removeCallbacks(tick);
    }

    private int adjacent(int direction) {
        int target = index + direction;
        return target >= 0 && target < attempt.questionCount() ? target : -1;
    }

    private void navigate(int direction) {
        int next = adjacent(direction);
        if (next < 0) return;
        if (!review && direction > 0 && crossesPart(next)) {
            // Ranh giới Part có màn nghỉ để người học chủ động tiếp tục; lưu audio/đồng hồ
            // của unit cũ trước khi nhả player, rồi giữ đích trong breakTarget.
            rememberPosition();
            rememberReading();
            resumePlayback = resumePlayback || playing;
            breakTarget = next;
            audio.release();
            ready = false;
            playing = false;
            renderBreak();
            return;
        }
        moveTo(next);
    }

    private void renderBreak() {
        boolean resting = breakTarget >= 0;
        findViewById(R.id.listeningPartBreak).setVisibility(resting ? View.VISIBLE : View.GONE);
        findViewById(R.id.listeningContent).setVisibility(resting ? View.GONE : View.VISIBLE);
        findViewById(R.id.listeningNavigation).setVisibility(resting ? View.GONE : View.VISIBLE);
        if (resting) {
            ((TextView) findViewById(R.id.listeningBreakTitle)).setText(
                    getString(R.string.listening_part_break,
                            ListeningSetupUi.partTitle(this, attempt.unitAt(breakTarget).part)));
        }
    }

    private void moveTo(int next) {
        // index đi theo câu phẳng, còn player/state đi theo unit: P3 index 0,1,2 cùng
        // unit A/audio A; index 3 chuyển sang unit B/audio B. Đổi câu trong A chỉ render
        // lại View ở Activity này; chỉ đổi unit mới cần chuẩn bị media khác.
        boolean newUnit = attempt.unitIndex(next) != unit();
        if (newUnit) {
            // Cùng unit (ví dụ câu 1→2 trong P3/P4) chỉ đổi câu; sang unit mới mới reset
            // trạng thái phát/đọc, nạp ảnh và audio tương ứng.
            if (breakTarget < 0) {
                rememberPosition();
                rememberReading();
            }
            resumePlayback = false;
            transcriptOpen = false;
            translationOpen = false;
        }
        boolean newPart = crossesPart(next);
        index = next;
        breakTarget = -1;
        renderBreak();
        if (newUnit) {
            if ((newPart || currentPart() == 1 || currentPart() >= 3) && !review) {
                findViewById(R.id.listeningContent).scrollTo(0, 0);
            }
            displayImage();
            prepareAudio();
            startReadingClock();
        }
        displayQuestion();
    }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (attempt != null && breakTarget < 0 && currentPart() >= 3) {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
                swipeX = event.getX();
                swipeY = event.getY();
                View seekBar = findViewById(R.id.seekAudio);
                android.graphics.Rect bounds = new android.graphics.Rect();
                seekBar.getGlobalVisibleRect(bounds);
                swipeCandidate = !bounds.contains((int) event.getRawX(), (int) event.getRawY());
            } else if (event.getActionMasked() == MotionEvent.ACTION_UP && swipeCandidate) {
                float dx = event.getX() - swipeX;
                float dy = event.getY() - swipeY;
                int next = adjacent(dx < 0 ? 1 : -1);
                if (Math.abs(dx) > 64 * getResources().getDisplayMetrics().density
                        && Math.abs(dx) > 1.5f * Math.abs(dy)
                        && next >= 0 && attempt.unitIndex(next) == unit()) {
                    MotionEvent cancel = MotionEvent.obtain(event);
                    cancel.setAction(MotionEvent.ACTION_CANCEL);
                    super.dispatchTouchEvent(cancel);
                    cancel.recycle();
                    moveTo(next);
                    return true;
                }
            }
        }
        return super.dispatchTouchEvent(event);
    }

    private void displayImage() {
        int request = ++imageRequest;
        ImageView image = findViewById(R.id.imgListening);
        Glide.with(this).clear(image);
        String url = attempt.unitAt(index).imageUrl;
        boolean hasImage = url != null && !url.isEmpty();
        imageReady = false;
        imageFailed = false;
        View retry = findViewById(R.id.btnRetryImage);
        retry.setVisibility(View.GONE);
        image.setOnClickListener(null);
        image.setClickable(false);
        image.setVisibility(hasImage ? View.VISIBLE : View.GONE);
        renderPlayback();
        if (!hasImage) return;
        Glide.with(this).load(url).timeout(20_000)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_report_image)
                .listener(new RequestListener<Drawable>() {
                    @Override public boolean onLoadFailed(@Nullable GlideException error, Object model,
                                                          Target<Drawable> target, boolean first) {
                        if (request != imageRequest) return true;
                        imageFailed = true;
                        retry.setVisibility(View.VISIBLE);
                        renderPlayback();
                        return false;
                    }

                    @Override public boolean onResourceReady(Drawable photo, Object model, Target<Drawable> target,
                                                             DataSource source, boolean first) {
                        if (request != imageRequest) return true;
                        // Glide attaches the photo to the view after this callback returns.
                        clock.post(() -> {
                            if (request != imageRequest || isFinishing()) return;
                            imageReady = true;
                            enableImageZoom(image);
                            renderPlayback();
                            maybeAutoplay();
                        });
                        return false;
                    }
                }).into(image);
    }

    private void enableImageZoom(ImageView image) {
        image.setContentDescription(getString(R.string.listening_zoom_photo));
        image.setOnClickListener(v -> {
            ImageView large = new ImageView(this);
            large.setScaleType(ImageView.ScaleType.FIT_CENTER);
            large.setMinimumHeight(getResources().getDisplayMetrics().heightPixels / 2);
            large.setContentDescription(getString(R.string.listening_question_photo));
            Drawable photo = image.getDrawable();
            if (photo == null || photo.getConstantState() == null) return;
            large.setImageDrawable(photo.getConstantState().newDrawable(getResources()));
            new AlertDialog.Builder(this).setView(large).setPositiveButton(getString(R.string.listening_close), null).show();
        });
    }

    private void displayQuestion() {
        // Hiển thị câu hiện tại trên danh sách phẳng; metadata nhóm trong attempt ánh xạ
        // câu về unit để nhãn, loại lựa chọn và nút điều hướng theo đúng Part.
        ((TextView) findViewById(R.id.practiceHeaderTitle)).setText(ListeningSetupUi.partTitle(this, currentPart()));
        ListeningSubQuestion q = attempt.questionAt(index);
        String position = getString(R.string.listening_question_position, index + 1, attempt.questionCount());
        ((TextView) findViewById(R.id.tvQuestionNumber)).setText(position);
        findViewById(R.id.tvQuestionNumber).setVisibility(View.VISIBLE);
        findViewById(R.id.tvListeningQuestion).setVisibility(View.VISIBLE);
        findViewById(R.id.layoutAnswers).setVisibility(View.VISIBLE);
        findViewById(R.id.listeningGroupQuestions).setVisibility(View.GONE);
        TextView reviewPlay = findViewById(R.id.btnReviewPlayAudio);
        reviewPlay.setText(currentPart() >= 3 ? R.string.listening_review_play_group
                : R.string.listening_review_play_question);
        reviewPlay.setContentDescription(getString(currentPart() >= 3
                ? R.string.listening_review_play_group : R.string.listening_review_play_question));
        ((TextView) findViewById(R.id.tvListeningQuestion)).setText(currentPart() >= 3 ? q.question
                : currentPart() == 1 ? getString(R.string.listening_prompt_p1) : getString(R.string.listening_prompt_p2));
        for (int i = 0; i < optionIds.length; i++) {
            String letter = String.valueOf((char) ('A' + i));
            View option = findViewById(optionIds[i]);
            option.setVisibility(currentPart() == 2 && i == 3 ? View.GONE : View.VISIBLE);
            option.setEnabled(!review);
            boolean selected = letter.equals(answers.get(index));
            ((RadioButton) findViewById(radioIds[i])).setChecked(selected);
            option.setBackgroundResource(selected ? R.drawable.bg_listening_answer_selected : R.drawable.bg_listening_answer_option);
            ((TextView) findViewById(textIds[i])).setText(review || currentPart() >= 3 ? q.option(i) : "");
        }
        TextView previous = findViewById(R.id.btnListeningPrevious);
        int previousIndex = adjacent(-1);
        boolean canGoBack = previousIndex >= 0;
        previous.setEnabled(canGoBack);
        previous.setText(crossesPart(previousIndex) ? R.string.listening_previous_part
                : crossesSegment(previousIndex) ? R.string.listening_previous_passage
                : R.string.listening_previous_question);
        previous.setTextColor(getColor(previous.isEnabled() ? R.color.listening_field_text
                : R.color.listening_muted_text));
        int nextIndex = adjacent(1);
        boolean canAdvance = nextIndex >= 0;
        TextView next = findViewById(R.id.btnListeningNext);
        next.setEnabled(canAdvance || !review);
        boolean last = !canAdvance && !review;
        next.setText(last ? R.string.listening_submit
                : crossesPart(nextIndex) ? R.string.listening_next_part
                : crossesSegment(nextIndex) ? R.string.listening_next_passage
                : R.string.listening_next_question);
        next.setBackgroundResource(next.isEnabled() ? R.drawable.bg_button_blue : R.drawable.bg_white_card);
        next.setTextColor(getColor(next.isEnabled() ? R.color.listening_on_button
                : R.color.listening_muted_text));
        TextView submit = findViewById(R.id.btnSubmit);
        submit.setText(getString(R.string.listening_back_to_results));
        submit.setVisibility(View.GONE);
        findViewById(R.id.listeningExplanation).setVisibility(review ? View.VISIBLE : View.GONE);
        if (review) displayReview();
    }

    private boolean crossesPart(int target) {
        return target >= 0 && attempt.unitAt(target).part != currentPart();
    }

    private boolean crossesSegment(int target) {
        return currentPart() >= 3 && target >= 0 && attempt.unitIndex(target) != unit();
    }

    private void displayReview() {
        ListeningSession session = attempt.unitAt(index);
        ListeningSubQuestion q = attempt.questionAt(index);
        String chosen = answers.get(index);
        String explanation = hasText(q.explanation) ? q.explanation : getString(R.string.listening_no_explanation);
        ((TextView) findViewById(R.id.tvListeningExplanation)).setText(
                getString(R.string.listening_explanation,
                        chosen.isEmpty() ? getString(R.string.listening_unanswered) : chosen,
                        q.correctAnswer, explanation));
        String source = session.transcriptSource;
        String vietnamese = session.transcriptVietnamese;
        if (!hasText(source) || !hasText(vietnamese)) {
            JSONObject local = ListeningTranslations.lookup(this, session);
            if (local != null) {
                if (!hasText(source)) source = local.optString("source");
                if (!hasText(vietnamese)) vietnamese = local.optString("vi");
            }
        }
        if (!hasText(source)) source = getString(R.string.listening_audio_source);
        showReviewSection(R.id.btnTranscript, R.id.tvTranscript, getString(R.string.listening_transcript),
                hasText(session.audioText) ? getString(R.string.listening_transcript_caption, source, session.audioText) : null,
                transcriptOpen);
        showReviewSection(R.id.btnTranslation, R.id.tvTranslation, getString(R.string.listening_vietnamese_translation),
                vietnamese, translationOpen);
    }

    private boolean hasText(String value) { return value != null && !value.trim().isEmpty(); }

    private void showReviewSection(int buttonId, int contentId, String title, String body, boolean open) {
        TextView button = findViewById(buttonId);
        TextView content = findViewById(contentId);
        button.setVisibility(hasText(body) ? View.VISIBLE : View.GONE);
        button.setText(getString(open ? R.string.listening_collapse_label : R.string.listening_expand_label, title));
        content.setVisibility(hasText(body) && open ? View.VISIBLE : View.GONE);
        content.setText(body);
    }

    private void confirmSubmit() {
        // Điểm được tính từ snapshot và đáp án hiện có; chỉ ghi thống kê sau khi người học
        // xác nhận, còn chế độ review chỉ đóng màn xem lại.
        if (submitted || breakTarget >= 0) return;
        if (review) { finish(); return; }
        int[] score = attempt.score(answers);
        new AlertDialog.Builder(this).setTitle(getString(R.string.listening_confirm_submit))
                .setMessage(getString(R.string.listening_submit_summary, attempt.questionCount() - score[2], score[2]))
                .setNegativeButton(getString(R.string.listening_keep_practicing), null)
                .setPositiveButton(getString(R.string.listening_submit), (dialog, which) -> submit(score)).show();
    }

    private void submit(int[] score) {
        if (submitted) return;
        // Chỉ sau nút xác nhận mới cộng đúng/tổng vào ListeningStats; total là questionCount,
        // nên đáp án sai và bỏ trống vẫn tăng mẫu số. Thi thử dùng TestPart/MockSubmission.
        // Nếu SharedPreferences báo ghi lỗi, giữ màn làm bài để người học thử nộp lại.
        if (!ListeningStats.get(this).record(score[0], attempt.questionCount())) {
            Toast.makeText(this, getString(R.string.listening_stats_failed), Toast.LENGTH_LONG).show();
            return;
        }
        submitted = true;
        audio.pause();
        Intent result = carryAttempt(new Intent(this, ListeningResult.class))
                .putStringArrayListExtra("answers", answers)
                .putExtra("elapsed", Math.max(0L, SystemClock.elapsedRealtime() - startedAt))
                .putExtra(ListeningIntro.EXTRA_REPLAY, replayAllowed);
        startActivity(result);
        finish();
    }

    private Intent carryAttempt(Intent intent) {
        if (attemptId != null) return intent.putExtra(ListeningAttempt.EXTRA_ID, attemptId);
        return intent.putExtra("session", attempt.unitAt(0));
    }

    private void leave() {
        if (breakTarget >= 0) {
            breakTarget = -1;
            renderBreak();
            prepareAudio();
            startReadingClock();
            return;
        }
        if (review) { finish(); return; }
        new AlertDialog.Builder(this).setTitle(getString(R.string.listening_confirm_leave))
                .setMessage(getString(R.string.listening_confirm_leave_detail))
                .setNegativeButton(getString(R.string.listening_stay), null).setPositiveButton(getString(R.string.listening_leave), (dialog, which) -> finish()).show();
    }

    private void updateSpeed() {
        TextView button = findViewById(R.id.btnSpeed);
        button.setText(getString(R.string.listening_speed_value, speed));
        button.setContentDescription(getString(R.string.listening_speed_description, speed));
    }

    private void prepareAudio() {
        ready = false;
        playing = false;
        seek.setMax(0);
        audioTime.setText(getString(R.string.listening_audio_time_initial));
        // Khi không cho nghe lại, audio đã hết hoặc mất vị trí sau lỗi không được tải lại;
        // tránh biến thao tác đổi câu/khôi phục Activity thành một lượt nghe thứ hai.
        if (!replayAllowed && (completed[unit()] || positionLost[unit()])) {
            audio.release();
            findViewById(R.id.btnRetryAudio).setVisibility(View.GONE);
            renderPlayback();
            return;
        }
        audio.prepare(attempt.unitAt(index).audioUrl, positions[unit()], speed, true);
    }

    private void rememberPosition() {
        if (active && breakTarget < 0 && (!completed[unit()] || playing)) positions[unit()] = audio.position();
    }

    static String formatTime(long ms) {
        long seconds = ms / 1000;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    @Override protected void onResume() {
        super.onResume();
        if (audio == null) return;
        active = true;
        if (breakTarget >= 0) return;
        // Player được tạo lại theo lifecycle; prepareAudio nhận vị trí đã nhớ và callback
        // resumePlayback chỉ tiếp tục đoạn người học đã chủ động bắt đầu trước đó.
        prepareAudio();
        startReadingClock();
    }

    @Override protected void onPause() {
        if (active) {
            rememberPosition();
            rememberReading();
            // Chỉ phát tiếp audio đã được người học bắt đầu; unit mới vẫn chờ thao tác Play.
            resumePlayback = !review && (resumePlayback || playing);
            active = false;
            audio.release();
        }
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (attempt == null) return;
        rememberPosition();
        // Activity mới đọc lại cùng snapshot của lượt làm, còn các mảng dưới giữ tiến độ từng nhóm.
        if (attemptId != null) out.putString(ListeningAttempt.EXTRA_ID, attemptId);
        else out.putSerializable("session", attempt.unitAt(0));
        out.putStringArrayList("answers", answers);
        out.putInt("index", index);
        out.putInt("breakTarget", breakTarget);
        out.putBoolean("review", review);
        out.putBoolean(ListeningIntro.EXTRA_REPLAY, replayAllowed);
        out.putIntArray("positions", positions);
        int[] savedReading = readingLeft.clone();
        if (readingDeadline != 0) {
            savedReading[unit()] = (int) Math.max(0, readingDeadline - SystemClock.elapsedRealtime());
        }
        out.putIntArray("readingLeft", savedReading);
        out.putBooleanArray("started", started);
        out.putBooleanArray("completed", completed);
        out.putBooleanArray("positionLost", positionLost);
        out.putBoolean("resumePlayback", !review && (resumePlayback || (active && playing)));
        out.putLong("startedAt", startedAt);
        out.putFloat("speed", speed);
        out.putBoolean("transcriptOpen", transcriptOpen);
        out.putBoolean("translationOpen", translationOpen);
    }

    @Override protected void onDestroy() {
        imageRequest++;
        clock.removeCallbacksAndMessages(null);
        if (isFinishing() && !review && !submitted) ListeningAttempt.discard(this, attemptId);
        super.onDestroy();
    }
}
