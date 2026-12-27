package com.example.finalproject.listening;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Set;
import java.util.TreeSet;

public class ListeningResult extends AppCompatActivity {
    private static final int COLUMNS = 5;
    private static final int[] STATUSES = {R.string.listening_correct, R.string.listening_incorrect,
            R.string.listening_unanswered};

    private ListeningAttempt attempt;
    private String attemptId;
    private ArrayList<String> answers;
    private int filter;
    private boolean allowReplay;
    private GridLayout grid;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        attempt = ListeningAttempt.read(this, getIntent().getExtras());
        attemptId = getIntent().getStringExtra(ListeningAttempt.EXTRA_ID);
        answers = getIntent().getStringArrayListExtra("answers");
        if (attempt == null || !attempt.isValid() || answers == null || answers.size() != attempt.questionCount()) {
            Toast.makeText(this, getString(R.string.listening_restore_result_failed), Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        filter = state == null ? -1 : state.getInt("filter", -1);
        allowReplay = getIntent().getBooleanExtra(ListeningIntro.EXTRA_REPLAY, true);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_listening_ybm_result);
        ((TextView) findViewById(R.id.practiceHeaderTitle)).setText(R.string.listening_results);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        Set<Integer> numbers = new TreeSet<>();
        for (int i = 0; i < attempt.unitCount(); i++) {
            ListeningSession unit = attempt.unit(i);
            int number = unit.testNumber();
            if (number > 0) numbers.add(number);
        }
        ArrayList<String> labels = new ArrayList<>();
        for (int number : numbers) labels.add(getString(R.string.listening_test_number, number));
        ((TextView) findViewById(R.id.listeningResultPart)).setText(
                (attempt.multiPart() ? getString(R.string.listening_mixed_result) : ListeningSetupUi.partTitle(this, attempt.part))
                + (labels.isEmpty() ? "" : "\n" + String.join(" · ", labels)));
        int[] score = attempt.score(answers);
        int total = attempt.questionCount();
        String duration = ListeningLearn.formatTime(getIntent().getLongExtra("elapsed", 0));
        ((TextView) findViewById(R.id.listeningResultScore)).setText(
                getString(R.string.listening_result_score, score[0], total, score[0] * 100 / total, duration));
        ((TextView) findViewById(R.id.listeningResultDetails)).setText(
                getString(R.string.listening_result_details, score[0], score[1], score[2]));
        if (attempt.multiPart()) renderPartScores();
        grid = findViewById(R.id.listeningReviewGrid);
        grid.setColumnCount(COLUMNS);
        int[] filters = {R.id.filterListeningAll, R.id.filterListeningCorrect,
                R.id.filterListeningWrong, R.id.filterListeningBlank};
        for (int i = 0; i < filters.length; i++) {
            final int status = i - 1;
            findViewById(filters[i]).setOnClickListener(v -> {
                filter = status;
                renderGrid();
            });
        }
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.retryListeningAll).setOnClickListener(v -> retry(false));
        View retryMistakes = findViewById(R.id.retryListeningMistakes);
        retryMistakes.setEnabled(score[1] + score[2] > 0);
        retryMistakes.setOnClickListener(v -> retry(true));
        renderGrid();
    }

    private void renderPartScores() {
        int[][] scores = attempt.scoreByPart(answers);
        ArrayList<String> lines = new ArrayList<>();
        for (int part = 1; part <= 4; part++) {
            int[] score = scores[part];
            int total = score[0] + score[1] + score[2];
            if (total == 0) continue;
            lines.add(getString(R.string.listening_result_part_score,
                    part, score[0], total, score[1], score[2]));
        }
        TextView breakdown = findViewById(R.id.listeningResultBreakdown);
        breakdown.setText(String.join("\n", lines));
        breakdown.setVisibility(View.VISIBLE);
    }

    private void renderGrid() {
        grid.removeAllViews();
        int[] filters = {R.id.filterListeningAll, R.id.filterListeningCorrect,
                R.id.filterListeningWrong, R.id.filterListeningBlank};
        for (int i = 0; i < filters.length; i++) {
            View button = findViewById(filters[i]);
            button.setSelected(i - 1 == filter);
        }
        int[] statusColors = {R.color.listening_correct, R.color.listening_wrong, R.color.listening_secondary_text};
        int cell = 0;
        for (int i = 0; i < attempt.questionCount(); i++) {
            int status = attempt.questionStatus(i, answers);
            if (filter >= 0 && filter != status) continue;
            Button button = new Button(this);
            button.setText(String.valueOf(i + 1));
            button.setContentDescription(getString(R.string.listening_result_question, i + 1, getString(STATUSES[status])));
            button.setBackgroundTintList(ColorStateList.valueOf(getColor(R.color.listening_card)));
            button.setTextColor(getColor(statusColors[status]));
            GridLayout.LayoutParams params = new GridLayout.LayoutParams(
                    GridLayout.spec(cell / COLUMNS), GridLayout.spec(cell % COLUMNS, 1f));
            params.width = 0;
            button.setLayoutParams(params);
            cell++;
            final int index = i;
            button.setOnClickListener(v -> review(index));
            grid.addView(button);
        }
        findViewById(R.id.listeningEmptyFilter).setVisibility(cell == 0 ? View.VISIBLE : View.GONE);
    }

    private void review(int index) {
        Intent intent = new Intent(this, ListeningLearn.class)
                .putExtra("review", true)
                .putExtra("index", index)
                .putExtra("filter", filter)
                .putStringArrayListExtra("answers", answers);
        if (attemptId != null) intent.putExtra(ListeningAttempt.EXTRA_ID, attemptId);
        else intent.putExtra("session", attempt.unitAt(0));
        startActivity(intent);
    }

    private void retry(boolean mistakesOnly) {
        if (isFinishing()) return;
        ListeningAttempt retry = attempt.retry(answers, mistakesOnly);
        if (!retry.isValid()) return;
        try {
            startActivity(new Intent(this, ListeningLearn.class)
                    .putExtra(ListeningAttempt.EXTRA_ID, retry.save(this))
                    .putExtra(ListeningIntro.EXTRA_REPLAY, allowReplay));
            finish();
        } catch (IOException error) {
            Toast.makeText(this, getString(R.string.listening_retry_failed), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("filter", filter);
    }

    @Override protected void onDestroy() {
        if (isFinishing()) ListeningAttempt.discard(this, attemptId);
        super.onDestroy();
    }
}
