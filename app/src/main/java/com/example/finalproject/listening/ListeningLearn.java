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
import android.widget.LinearLayout;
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
import java.util.Objects;
import java.util.UUID;

public class ListeningLearn extends AppCompatActivity {
    private static final int READ_MS = 10_000;
    private final Handler clock = new Handler(Looper.getMainLooper());
    private ListeningAttempt attempt;
    private String attemptId;
    private String statsAttemptId, statsOwner;
    private ArrayList<String> answers;
    private int index;
    private int breakTarget = -1;
    private int filter;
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
        Bundle input = state == null ? getIntent().getExtras() : state;
        attempt = ListeningAttempt.read(this, input);
        if (attempt == null || !attempt.isValid()) {
            Toast.makeText(this, getString(R.string.listening_restore_attempt_failed), Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        attemptId = input.getString(ListeningAttempt.EXTRA_ID);
        statsAttemptId = attemptId != null ? attemptId : input.getString("statsAttemptId");
        if (statsAttemptId == null) statsAttemptId = UUID.randomUUID().toString();
        answers = input.getStringArrayList("answers");
        if (answers == null || answers.size() != attempt.questionCount()) {
            answers = new ArrayList<>();
            for (int i = 0; i < attempt.questionCount(); i++) answers.add("");
        }
        index = Math.max(0, Math.min(input.getInt("index"), attempt.questionCount() - 1));
        breakTarget = input.getInt("breakTarget", -1);
        filter = input.getInt("filter", -1);
        review = input.getBoolean("review");
        if (!review) statsOwner = state == null ? ListeningStats.currentUid() : state.getString("statsOwner");
        replayAllowed = review || input.getBoolean(ListeningIntro.EXTRA_REPLAY, true);
        speed = input.getFloat("speed", 1f);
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

    private int unit() { return attempt.unitIndex(index); }
    private int currentPart() { return attempt.unit(unit()).part; }

    private boolean canPlay() {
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
        if (!review && currentPart() >= 3) {
            int targetUnit = unit() + direction;
            if (targetUnit < 0 || targetUnit >= attempt.unitCount()) return -1;
            int target = 0;
            for (int i = 0; i < targetUnit; i++) target += attempt.unit(i).questions.size();
            return target;
        }
        for (int next = index + direction; next >= 0 && next < attempt.questionCount(); next += direction) {
            if (!review || filter < 0 || attempt.questionStatus(next, answers) == filter) return next;
        }
        return -1;
    }

    private void navigate(int direction) {
        int next = adjacent(direction);
        if (next < 0) return;
        if (!review && direction > 0 && crossesPart(next)) {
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
        boolean newUnit = attempt.unitIndex(next) != unit();
        if (newUnit) {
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
        ((TextView) findViewById(R.id.practiceHeaderTitle)).setText(ListeningSetupUi.partTitle(this, currentPart()));
        ListeningSubQuestion q = attempt.questionAt(index);
        String position = getString(R.string.listening_question_position, index + 1, attempt.questionCount());
        ((TextView) findViewById(R.id.tvQuestionNumber)).setText(position);
        boolean groupedPage = currentPart() >= 3 && !review;
        findViewById(R.id.tvQuestionNumber).setVisibility(groupedPage ? View.GONE : View.VISIBLE);
        findViewById(R.id.tvListeningQuestion).setVisibility(groupedPage ? View.GONE : View.VISIBLE);
        findViewById(R.id.layoutAnswers).setVisibility(groupedPage ? View.GONE : View.VISIBLE);
        findViewById(R.id.listeningGroupQuestions).setVisibility(groupedPage ? View.VISIBLE : View.GONE);
        if (groupedPage) renderGroupQuestions();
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

    private void renderGroupQuestions() {
        LinearLayout container = findViewById(R.id.listeningGroupQuestions);
        container.removeAllViews();
        int currentUnit = unit();
        int first = index;
        while (first > 0 && attempt.unitIndex(first - 1) == currentUnit) first--;
        int groupSize = attempt.unit(currentUnit).questions.size();
        for (int offset = 0; offset < groupSize; offset++) {
            int questionIndex = first + offset;
            ListeningSubQuestion question = attempt.questionAt(questionIndex);
            LinearLayout card = new LinearLayout(this);
            card.setId(new int[]{R.id.listeningGroupQuestion1, R.id.listeningGroupQuestion2,
                    R.id.listeningGroupQuestion3}[offset]);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12), dp(12), dp(12), dp(8));
            card.setBackgroundResource(R.drawable.bg_white_card);
            card.setElevation(dp(2));
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
            cardParams.topMargin = dp(10);
            container.addView(card, cardParams);
            TextView number = new TextView(this);
            number.setText(getString(R.string.listening_question_position,
                    questionIndex + 1, attempt.questionCount()));
            number.setTextColor(getColor(R.color.listening_muted_text));
            number.setTextSize(13);
            number.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(number);
            TextView prompt = new TextView(this);
            prompt.setText(question.question);
            prompt.setTextColor(getColor(R.color.listening_text));
            prompt.setTextSize(16);
            prompt.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams promptParams = new LinearLayout.LayoutParams(-1, -2);
            promptParams.topMargin = dp(8);
            card.addView(prompt, promptParams);
            for (int choice = 0; choice < 4; choice++) {
                final int selectedChoice = choice;
                String letter = String.valueOf((char) ('A' + choice));
                RadioButton option = new RadioButton(this);
                int[][] groupOptionIds = {
                        {R.id.listeningGroup1A, R.id.listeningGroup1B, R.id.listeningGroup1C, R.id.listeningGroup1D},
                        {R.id.listeningGroup2A, R.id.listeningGroup2B, R.id.listeningGroup2C, R.id.listeningGroup2D},
                        {R.id.listeningGroup3A, R.id.listeningGroup3B, R.id.listeningGroup3C, R.id.listeningGroup3D}
                };
                option.setId(groupOptionIds[offset][choice]);
                option.setText(letter + "  " + question.option(choice));
                option.setTextColor(getColor(R.color.listening_text));
                option.setTextSize(14);
                option.setChecked(letter.equals(answers.get(questionIndex)));
                option.setOnClickListener(view -> {
                    answers.set(questionIndex, letter);
                    renderGroupQuestions();
                });
                card.addView(option, new LinearLayout.LayoutParams(-1, dp(48)));
            }
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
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
        if (!Objects.equals(statsOwner, ListeningStats.currentUid())) {
            Toast.makeText(this, getString(R.string.listening_submit_account), Toast.LENGTH_LONG).show();
            return;
        }
        if (!ListeningStats.get(this).record(statsAttemptId, score[0], attempt.questionCount())) {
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
        prepareAudio();
        startReadingClock();
    }

    @Override protected void onPause() {
        if (active) {
            rememberPosition();
            rememberReading();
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
        if (attemptId != null) out.putString(ListeningAttempt.EXTRA_ID, attemptId);
        else out.putSerializable("session", attempt.unitAt(0));
        out.putString("statsAttemptId", statsAttemptId);
        out.putString("statsOwner", statsOwner);
        out.putStringArrayList("answers", answers);
        out.putInt("index", index);
        out.putInt("breakTarget", breakTarget);
        out.putInt("filter", filter);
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
