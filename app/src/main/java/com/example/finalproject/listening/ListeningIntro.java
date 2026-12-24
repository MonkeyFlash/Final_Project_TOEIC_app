package com.example.finalproject.listening;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.NumberPicker;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.example.finalproject.R;

import java.io.IOException;
import java.util.Random;

public class ListeningIntro extends AppCompatActivity {
    static final String EXTRA_REPLAY = "allowReplay";

    private IntroState model;
    private int part, selectedTest, selectedCount;
    private boolean choosingTest;
    private TextView status, start, testButton, countLabel;
    private CheckBox replay;
    private NumberPicker count;

    public static String partName(int part) {
        String[] names = {"", "Photographs", "Question–Response", "Conversations", "Talks"};
        return part >= 1 && part <= 4 ? "Part " + part + " · " + names[part] : "Listening";
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        part = getIntent().getIntExtra("part", 0);
        if (part < 1 || part > 4) { finish(); return; }
        model = new ViewModelProvider(this).get(IntroState.class);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_listening_intro);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        status = findViewById(R.id.tvIntroStatus);
        start = findViewById(R.id.btnStartListening);
        testButton = findViewById(R.id.btnBrowseListening);
        countLabel = findViewById(R.id.listeningCountLabel);
        count = findViewById(R.id.listeningCount);
        replay = findViewById(R.id.listeningAllowReplay);
        choosingTest = state != null && state.getBoolean("choosingTest");
        selectedTest = state == null ? 1 : state.getInt("test", 1);
        selectedCount = state == null ? ListeningAttempt.unitLimit(part) : state.getInt("count");
        replay.setChecked(state == null || state.getBoolean(EXTRA_REPLAY, true));
        ((TextView) findViewById(R.id.tvIntroPart)).setText(partName(part));
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.listeningInfo).setOnClickListener(v -> showInfo());
        findViewById(R.id.btnRetryListening).setOnClickListener(v -> {
            if (model.catalog == null || model.catalog.entries.isEmpty()) model.load(part, true);
            else prepare();
        });
        android.widget.RadioGroup mode = findViewById(R.id.listeningMode);
        mode.check(choosingTest ? R.id.listeningByTest : R.id.listeningRandom);
        mode.setOnCheckedChangeListener((group, id) -> {
            choosingTest = id == R.id.listeningByTest;
            render();
        });
        count.setMinValue(1);
        count.setMaxValue(ListeningAttempt.catalogLimit(part));
        count.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                view.setVerticalFadingEdgeEnabled(false));
        count.setDescendantFocusability(NumberPicker.FOCUS_BLOCK_DESCENDANTS);
        count.setValue(selectedCount);
        count.setOnValueChangedListener((picker, oldValue, newValue) -> {
            selectedCount = newValue;
            render();
        });
        testButton.setOnClickListener(v -> showTests());
        start.setOnClickListener(v -> prepare());
        model.changed.observe(this, ignored -> render());
        if (!model.requested) model.load(part, false);
        render();
    }

    private void showInfo() {
        String detail;
        switch (part) {
            case 1: detail = "Nghe bốn mô tả và chọn câu phù hợp với ảnh."; break;
            case 2: detail = "Nghe câu hỏi và ba phản hồi. Chọn A, B hoặc C."; break;
            case 3: detail = "Đọc trước 10 giây rồi nghe hội thoại. Vuốt giữa ba câu của cùng đoạn."; break;
            default: detail = "Đọc trước 10 giây rồi nghe bài nói. Vuốt giữa ba câu của cùng đoạn."; break;
        }
        new AlertDialog.Builder(this).setTitle(partName(part)).setMessage(detail
                        + "\n\nBật nghe lại để tua và phát lại thủ công. Khi tắt, bạn vẫn có thể tạm dừng và tiếp tục.")
                .setPositiveButton("Đóng", null).show();
    }

    private void showTests() {
        String[] labels = new String[ListeningRepository.YBM_TEST_COUNT];
        for (int i = 0; i < labels.length; i++) labels[i] = ListeningYbm.label(i + 1);
        new AlertDialog.Builder(this).setTitle("Chọn đề")
                .setSingleChoiceItems(labels, selectedTest - 1, (dialog, which) -> {
                    selectedTest = which + 1;
                    render();
                    dialog.dismiss();
                }).setNegativeButton("Đóng", null).show();
    }

    private void render() {
        boolean preparing = model.preparing || model.pending != null;
        testButton.setVisibility(choosingTest ? View.VISIBLE : View.GONE);
        testButton.setText(ListeningYbm.label(selectedTest) + " ▾");
        testButton.setEnabled(!preparing);
        count.setEnabled(!preparing);
        replay.setEnabled(!preparing);
        findViewById(R.id.listeningByTest).setEnabled(!preparing);
        findViewById(R.id.listeningRandom).setEnabled(!preparing);
        count.setVisibility(choosingTest ? View.GONE : View.VISIBLE);
        countLabel.setVisibility(choosingTest ? View.GONE : View.VISIBLE);
        if (model.catalog != null && !model.catalog.entries.isEmpty()) {
            int available = Math.min(model.catalog.entries.size(), ListeningAttempt.catalogLimit(part));
            selectedCount = Math.min(selectedCount, available);
            count.setMaxValue(available);
            count.setValue(selectedCount);
        }
        countLabel.setText(part <= 2 ? selectedCount + " câu" : selectedCount + " đoạn · "
                + selectedCount * 3 + " câu");
        start.setText(choosingTest ? "Luyện trọn Part" : "Luyện ngẫu nhiên");
        start.setEnabled(!model.loading && !preparing && model.catalog != null && !model.catalog.entries.isEmpty());
        status.setText(model.message);
        findViewById(R.id.btnRetryListening).setVisibility(model.retryAvailable ? View.VISIBLE : View.GONE);
        if (model.pending != null && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                && !isFinishing()) {
            launchAttempt();
        }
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
            Toast.makeText(this, "Không mở được lượt luyện.", Toast.LENGTH_LONG).show();
        }
    }

    private void prepare() {
        model.prepare(choosingTest, selectedTest, selectedCount, replay.isChecked());
    }

    @Override protected void onPostResume() {
        super.onPostResume();
        if (model != null) render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("choosingTest", choosingTest);
        out.putInt("test", selectedTest);
        out.putInt("count", selectedCount);
        out.putBoolean(EXTRA_REPLAY, replay.isChecked());
        super.onSaveInstanceState(out);
    }

    public static final class IntroState extends ViewModel {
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
            message = "Đang tải kho đề…";
            changed.setValue(true);
            ListeningRepository.CatalogCallback callback = new ListeningRepository.CatalogCallback() {
                public void loaded(ListeningRepository.Catalog result) {
                    catalog = result;
                    loading = false;
                    retryTimedOut = false;
                    cancelRetry = null;
                    retryAvailable = result.entries.isEmpty();
                    message = retryAvailable ? ListeningRepository.INVALID_CATALOG : "";
                    changed.setValue(true);
                }

                public void failed(String reason) { fail(reason, false); }
                public void timedOut(String reason) { fail(reason, true); }
            };
            if (retry) cancelRetry = repository.retryCatalog(part, retryTimedOut, callback);
            else repository.loadCatalog(part, callback);
        }

        void prepare(boolean byTest, int test, int count, boolean replay) {
            if (loading || preparing || catalog == null || catalog.entries.isEmpty() || pending != null) return;
            preparing = true;
            retryAvailable = false;
            attemptReplay = replay;
            message = "Đang tải câu hỏi…";
            changed.setValue(true);
            ListeningRepository.AttemptCallback callback = new ListeningRepository.AttemptCallback() {
                public void loaded(ListeningAttempt attempt) {
                    preparing = false;
                    pending = attempt;
                    message = "";
                    changed.setValue(true);
                }

                public void failed(String reason) { fail(reason, false); }
            };
            if (byTest) repository.loadTest(catalog, test, callback);
            else repository.loadRandom(catalog, count, new Random(), callback);
        }

        private void fail(String reason, boolean timedOut) {
            cancelRetry = null;
            retryTimedOut = timedOut;
            loading = false;
            preparing = false;
            retryAvailable = true;
            message = reason;
            changed.setValue(true);
        }

        @Override protected void onCleared() {
            if (cancelRetry != null) cancelRetry.run();
        }
    }
}
