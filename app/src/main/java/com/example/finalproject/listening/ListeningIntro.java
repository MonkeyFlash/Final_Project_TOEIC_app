package com.example.finalproject.listening;

import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.finalproject.R;

import java.io.IOException;
import java.util.Random;

public class ListeningIntro extends AppCompatActivity {
    static final String EXTRA_REPLAY = "allowReplay";

    private IntroState model;
    private ListeningSetupUi ui;
    private int part, selectedTest;
    private boolean choosingTest;
    private TextView status, start, total;
    private CompoundButton replay;
    private ListeningSetupUi.Quantity count;
    private LinearLayout tests, randomPanel;
    private final TextView[] testButtons = new TextView[ListeningRepository.YBM_TEST_COUNT];

    public static String partName(int part) {
        String[] names = {"", "Photographs", "Question–Response", "Conversations", "Talks"};
        return part >= 1 && part <= 4 ? "Part " + part + " · " + names[part] : "Listening";
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        part = getIntent().getIntExtra("part", 0);
        if (part < 1 || part > 4) { finish(); return; }
        model = new ViewModelProvider(this).get(IntroState.class);
        ui = new ListeningSetupUi(this, R.layout.activity_listening_intro);
        status = findViewById(R.id.tvIntroStatus);
        start = findViewById(R.id.btnStartListening);
        total = findViewById(R.id.listeningMultiTotal);
        replay = findViewById(R.id.listeningAllowReplay);
        choosingTest = state == null || state.getBoolean("choosingTest");
        selectedTest = state == null ? 1 : state.getInt("test", 1);
        replay.setChecked(state == null || state.getBoolean(EXTRA_REPLAY, true));
        ui.setHeader(getString(R.string.listening_part_heading, part), R.string.listening_part_details);
        LinearLayout banner = findViewById(R.id.b5PartBanner);
        banner.setBackgroundResource(R.drawable.bg_white_card);
        banner.addView(ui.partCard(part, 61));

        bindInfo(ui);
        findViewById(R.id.btnRetryListening).setOnClickListener(v -> {
            if (model.catalog == null || model.catalog.entries.isEmpty()) model.load(part, true);
            else prepare();
        });
        tests = findViewById(R.id.b5TestPanel);
        configurePanel(tests, ui);
        addTests(ui);
        randomPanel = findViewById(R.id.b5CountPanel);
        configurePanel(randomPanel, ui);
        randomPanel.addView(ui.text(getString(part < 3 ? R.string.listening_questions_to_practice
                : R.string.listening_passages_to_practice), 15, R.color.b5_text, true));
        randomPanel.addView(ui.text(part >= 3 ? getString(R.string.listening_passage_detail)
                : getString(R.string.listening_random_detail), 12, R.color.b5_muted, false));
        String initial = String.valueOf(ListeningAttempt.unitLimit(part));
        if (state != null) initial = state.getString("countText", initial);
        count = new ListeningSetupUi.Quantity(ui, part, initial, this::render);
        count.input.setId(R.id.listeningCount);
        randomPanel.addView(count.view);

        RadioGroup mode = findViewById(R.id.listeningMode);
        mode.check(choosingTest ? R.id.listeningByTest : R.id.listeningRandom);
        mode.setOnCheckedChangeListener((group, id) -> {
            choosingTest = id == R.id.listeningByTest;
            if (choosingTest && count.input.hasFocus()) {
                count.input.clearFocus();
                androidx.core.view.WindowInsetsControllerCompat controller =
                        androidx.core.view.ViewCompat.getWindowInsetsController(count.input);
                if (controller != null) controller.hide(androidx.core.view.WindowInsetsCompat.Type.ime());
            }
            render();
        });
        start.setOnClickListener(v -> prepare());
        model.changed.observe(this, ignored -> render());
        if (!model.requested) model.load(part, false);
        render();
    }

    private void configurePanel(LinearLayout panel, ListeningSetupUi ui) {
        panel.setBackgroundResource(R.drawable.bg_white_card);
        panel.setElevation(ui.dp(2));
        panel.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(10));
    }

    private void addTests(ListeningSetupUi ui) {
        tests.addView(ui.text(getString(R.string.listening_select_test), 15, R.color.b5_text, true));
        tests.addView(ui.text(getString(R.string.listening_test_detail, part), 12, R.color.b5_muted, false));
        LinearLayout row = null;
        for (int i = 0; i < testButtons.length; i++) {
            if (i % 5 == 0) {
                row = new LinearLayout(this);
                tests.addView(row);
            }
            int number = i + 1;
            android.widget.ToggleButton button = new android.widget.ToggleButton(this);
            String label = getString(R.string.listening_test_number, number);
            button.setTextOn(label);
            button.setTextOff(label);
            button.setText(label);
            button.setTextSize(11);
            button.setAllCaps(false);
            button.setGravity(android.view.Gravity.CENTER);
            button.setTextColor(getColor(R.color.b5_text));
            button.setPadding(0, 0, 0, 0);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setBackgroundTintList(null);
            button.setStateListAnimator(null);
            button.setBackgroundResource(R.drawable.b5_choice);
            ui.interaction(button);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(0, ui.dp(48), 1);
            size.setMargins(ui.dp(2), ui.dp(5), ui.dp(2), 0);
            row.addView(button, size);
            testButtons[i] = button;
            button.setOnClickListener(v -> {
                selectedTest = number;
                render();
            });
        }
    }

    private void bindInfo(ListeningSetupUi ui) {
        String detail;
        switch (part) {
            case 1: detail = getString(R.string.listening_hint_p1); break;
            case 2: detail = getString(R.string.listening_hint_p2); break;
            case 3: detail = getString(R.string.listening_hint_p3); break;
            default: detail = getString(R.string.listening_hint_p4); break;
        }
        ui.bindInfo(detail);
    }

    private void render() {
        boolean preparing = model.preparing || model.pending != null;
        boolean hasCatalog = model.catalog != null && !model.catalog.entries.isEmpty();
        tests.setVisibility(choosingTest ? View.VISIBLE : View.GONE);
        randomPanel.setVisibility(choosingTest ? View.GONE : View.VISIBLE);
        for (int i = 0; i < testButtons.length; i++) {
            ((CompoundButton) testButtons[i]).setChecked(i + 1 == selectedTest);
            testButtons[i].setEnabled(!preparing);
        }
        replay.setEnabled(!preparing);
        findViewById(R.id.listeningByTest).setEnabled(!preparing);
        findViewById(R.id.listeningRandom).setEnabled(!preparing);
        int limit = ListeningAttempt.catalogLimit(part);
        if (hasCatalog) limit = Math.min(limit, model.catalog.entries.size());
        boolean valid = count.render(part, limit, !preparing, !choosingTest);
        int units = choosingTest ? ListeningAttempt.unitLimit(part) : count.value();
        total.setText(choosingTest || valid
                ? ui.countLabel(part, units) : getString(R.string.listening_check_count));
        start.setEnabled(!model.loading && !preparing && hasCatalog && (choosingTest || valid));
        status.setText(model.message);
        status.setVisibility(model.message.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.btnRetryListening).setVisibility(model.retryAvailable ? View.VISIBLE : View.GONE);
        if (model.pending != null && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                && !isFinishing()) launchAttempt();
    }

    private void launchAttempt() {
        ListeningAttempt attempt = model.pending;
        model.pending = null;
        render();
        try {
            startActivity(new Intent(this, ListeningLearn.class)
                    .putExtra(ListeningAttempt.EXTRA_ID, attempt.save(this))
                    .putExtra(EXTRA_REPLAY, model.attemptReplay));
        } catch (IOException error) {
            Toast.makeText(this, getString(R.string.listening_open_failed), Toast.LENGTH_LONG).show();
        }
    }

    private void prepare() {
        if (start.isEnabled()) model.prepare(choosingTest, selectedTest, count.value(), replay.isChecked());
    }

    @Override protected void onPostResume() {
        super.onPostResume();
        if (model != null) render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        if (model != null) {
            out.putBoolean("choosingTest", choosingTest);
            out.putInt("test", selectedTest);
            out.putString("countText", count.input.getText().toString());
            out.putBoolean(EXTRA_REPLAY, replay.isChecked());
        }
        super.onSaveInstanceState(out);
    }

    public static final class IntroState extends AndroidViewModel {
        public IntroState(Application application) { super(application); }

        final MutableLiveData<Boolean> changed = new MutableLiveData<>();
        final ListeningRepository repository = new ListeningRepository();
        ListeningRepository.Catalog catalog;
        ListeningAttempt pending;
        boolean requested, loading, preparing, retryAvailable, retryTimedOut, attemptReplay;
        String message = "";
        Runnable cancelRetry;

        void load(int part, boolean retry) {
            if (loading || preparing) return;
            requested = true;
            loading = true;
            retryAvailable = false;
            message = getApplication().getString(R.string.listening_loading_catalog);
            changed.setValue(true);
            ListeningRepository.CatalogCallback callback = new ListeningRepository.CatalogCallback() {
                public void loaded(ListeningRepository.Catalog result) {
                    catalog = result;
                    loading = false;
                    retryTimedOut = false;
                    cancelRetry = null;
                    retryAvailable = result.entries.isEmpty();
                    message = retryAvailable ? getApplication().getString(R.string.listening_invalid_catalog) : "";
                    changed.setValue(true);
                }

                public void failed(int reason) { fail(reason, false); }
                public void timedOut(int reason) { fail(reason, true); }
            };
            if (retry) cancelRetry = repository.retryCatalog(part, retryTimedOut, callback);
            else repository.loadCatalog(part, callback);
        }

        void prepare(boolean byTest, int test, int count, boolean replay) {
            if (loading || preparing || catalog == null || catalog.entries.isEmpty() || pending != null) return;
            preparing = true;
            retryAvailable = false;
            attemptReplay = replay;
            message = getApplication().getString(R.string.listening_loading_questions);
            changed.setValue(true);
            ListeningRepository.AttemptCallback callback = new ListeningRepository.AttemptCallback() {
                public void loaded(ListeningAttempt attempt) {
                    preparing = false;
                    pending = attempt;
                    message = "";
                    changed.setValue(true);
                }

                public void failed(int reason, int part) { fail(reason, false); }
            };
            if (byTest) repository.loadTest(catalog, test, callback);
            else repository.loadRandom(catalog, count, new Random(), callback);
        }

        private void fail(int reason, boolean timedOut) {
            cancelRetry = null;
            retryTimedOut = timedOut;
            loading = false;
            preparing = false;
            retryAvailable = true;
            message = getApplication().getString(reason);
            changed.setValue(true);
        }

        @Override protected void onCleared() {
            if (cancelRetry != null) cancelRetry.run();
        }
    }
}
