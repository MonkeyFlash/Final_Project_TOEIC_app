package com.example.finalproject.listening;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.content.ContextCompat;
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

public class ListeningMultiIntro extends AppCompatActivity {
    static final String EXTRA_FULL = "listeningFull";
    private final CheckBox[] selected = new CheckBox[5];
    private final EditText[] fields = new EditText[5];
    private boolean full;
    private CheckBox replay;
    private TextView total, start, status;
    private MultiState model;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(this).get(MultiState.class);
        full = getIntent().getBooleanExtra(EXTRA_FULL, false);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_listening_intro);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        ((TextView) findViewById(R.id.tvIntroPart)).setText(full ? "Luyện toàn bộ" : "Luyện kết hợp");
        for (int id : new int[]{R.id.listeningMode, R.id.btnBrowseListening, R.id.listeningCount,
                R.id.listeningCountLabel}) findViewById(id).setVisibility(View.GONE);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        View info = findViewById(R.id.listeningInfo);
        info.setContentDescription("Hướng dẫn luyện nghe");
        info.setOnClickListener(v -> showInfo());

        replay = findViewById(R.id.listeningAllowReplay);
        replay.setChecked(state == null || state.getBoolean(ListeningIntro.EXTRA_REPLAY, true));
        total = findViewById(R.id.listeningMultiTotal);
        total.setVisibility(View.VISIBLE);
        start = findViewById(R.id.btnStartListening);
        start.setText("Bắt đầu luyện");
        status = findViewById(R.id.tvIntroStatus);
        LinearLayout parts = findViewById(R.id.listeningMultiParts);
        parts.setVisibility(View.VISIBLE);
        if (!full) ((LinearLayout) parts.getParent()).setFocusableInTouchMode(true);
        for (int part = 1; part <= 4; part++) addPart(parts, part, state);
        if (!full) ((LinearLayout) parts.getParent()).requestFocus();
        model.changed.observe(this, ignored -> render());
        render();
    }

    private void addPart(LinearLayout list, int part, Bundle state) {
        int units = ListeningAttempt.unitLimit(part);
        String label = "Part " + part;
        if (full) {
            TextView row = new TextView(this);
            row.setText(ListeningIntro.partName(part) + " · " + (part < 3
                    ? units + " câu" : units + " đoạn / " + units * 3 + " câu"));
            row.setTextSize(16);
            row.setTextColor(getColor(R.color.listening_text));
            row.setMinHeight(dp(48));
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            list.addView(row);
            return;
        }

        LinearLayout row = new LinearLayout(this);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        list.addView(row, new LinearLayout.LayoutParams(-1, -2));
        CheckBox box = new CheckBox(this);
        box.setText(label);
        box.setTextColor(ContextCompat.getColorStateList(this, R.color.listening_field_text));
        box.setButtonTintList(ContextCompat.getColorStateList(this, R.color.listening_choice));
        box.setTag("selectedPart" + part);
        // Start with two selected Parts so the first custom practice is ready to use.
        box.setChecked(state == null ? part <= 2 : state.getBoolean("selected" + part));
        row.addView(box, new LinearLayout.LayoutParams(0, -2, 1));
        EditText number = new EditText(this);
        String unitLabel = part < 3 ? "câu" : "đoạn";
        number.setContentDescription("Số " + unitLabel + " " + label);
        number.setTag("unitsPart" + part);
        number.setInputType(InputType.TYPE_CLASS_NUMBER);
        number.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
        number.setSingleLine();
        number.setTextColor(ContextCompat.getColorStateList(this, R.color.listening_field_text));
        number.setBackgroundTintList(ContextCompat.getColorStateList(this, R.color.listening_field_line));
        number.setText(state == null ? String.valueOf(units) : state.getString("count" + part));
        row.addView(number, new LinearLayout.LayoutParams(dp(76), -2));
        TextView unit = new TextView(this);
        unit.setText(part < 3 ? unitLabel : "đoạn × 3 câu");
        unit.setTextColor(getColor(R.color.listening_secondary_text));
        unit.setPadding(dp(8), 0, 0, 0);
        row.addView(unit, new LinearLayout.LayoutParams(dp(106), -2));
        selected[part] = box;
        fields[part] = number;
        box.setOnCheckedChangeListener((button, checked) -> {
            if (!checked) number.clearFocus();
            render();
        });
        number.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { render(); }
            public void afterTextChanged(Editable s) {}
        });
    }

    private void render() {
        boolean busy = model.loading || model.pending != null;
        int[] counts = new int[5];
        int parts = 0, questions = 0;
        boolean valid = true;
        for (int part = 1; part <= 4; part++) {
            if (!full) {
                selected[part].setEnabled(!busy);
                fields[part].setEnabled(!busy && selected[part].isChecked());
            }
            if (!full && !selected[part].isChecked()) {
                fields[part].setError(null);
                continue;
            }
            parts++;
            int units = full ? ListeningAttempt.unitLimit(part)
                    : fields[part].length() == 0 ? 0 : Integer.parseInt(fields[part].getText().toString());
            int limit = ListeningAttempt.catalogLimit(part);
            if (units < 1 || units > limit) {
                fields[part].setError("Nhập từ 1 đến " + limit);
                valid = false;
                continue;
            }
            if (!full) fields[part].setError(null);
            counts[part] = units;
            questions += units * (part < 3 ? 1 : 3);
        }
        total.setText(valid ? "Tổng: " + questions + " câu" : "Kiểm tra số câu hoặc số đoạn đã nhập.");
        status.setText(parts < 2 ? "Chọn từ 2 đến 4 Part." : model.message);
        boolean canStart = valid && parts >= 2 && !busy;
        start.setEnabled(canStart);
        replay.setEnabled(!busy);
        View retry = findViewById(R.id.btnRetryListening);
        retry.setVisibility(model.failed && canStart ? View.VISIBLE : View.GONE);
        View.OnClickListener load = view -> model.prepare(counts, replay.isChecked());
        start.setOnClickListener(load);
        retry.setOnClickListener(load);
        if (model.pending != null && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                && !isFinishing()) openAttempt();
    }

    private void openAttempt() {
        ListeningAttempt attempt = model.pending;
        model.pending = null;
        try {
            startActivity(new Intent(this, ListeningLearn.class)
                    .putExtra(ListeningAttempt.EXTRA_ID, attempt.save(this))
                    .putExtra(ListeningIntro.EXTRA_REPLAY, model.attemptReplay));
        } catch (IOException error) {
            Toast.makeText(this, "Không mở được lượt luyện. Hãy thử lại.", Toast.LENGTH_LONG).show();
        }
        render();
    }

    @Override protected void onPostResume() {
        super.onPostResume();
        render();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showInfo() {
        String detail = full
                ? "Bài luyện có đúng 100 câu từ 4 Part."
                : "Chọn 2–4 Part rồi nhập số câu hoặc số đoạn. Mỗi đoạn Part 3 và Part 4 có 3 câu.";
        new AlertDialog.Builder(this).setTitle(full ? "Luyện toàn bộ" : "Luyện kết hợp")
                .setMessage(detail + "\n\nCác Part xuất hiện theo thứ tự tăng dần. Bạn có thể nghỉ khi chuyển Part."
                        + "\n\nBật nghe lại để tua và phát lại. Khi tắt, bạn vẫn có thể tạm dừng và tiếp tục.")
                .setPositiveButton("Đóng", null).show();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean(ListeningIntro.EXTRA_REPLAY, replay.isChecked());
        if (!full) {
            for (int part = 1; part <= 4; part++) {
                out.putBoolean("selected" + part, selected[part].isChecked());
                out.putString("count" + part, fields[part].getText().toString());
            }
        }
        super.onSaveInstanceState(out);
    }

    public static final class MultiState extends ViewModel {
        final MutableLiveData<Boolean> changed = new MutableLiveData<>();
        final ListeningRepository repository = new ListeningRepository();
        boolean loading, failed, attemptReplay;
        String message = "";
        ListeningAttempt pending;

        void prepare(int[] counts, boolean replay) {
            if (loading || pending != null) return;
            loading = true;
            failed = false;
            attemptReplay = replay;
            message = "Đang tải câu hỏi…";
            changed.setValue(true);
            repository.loadMulti(counts, new Random(), new ListeningRepository.AttemptCallback() {
                public void loaded(ListeningAttempt attempt) {
                    loading = false;
                    message = "";
                    pending = attempt;
                    changed.setValue(true);
                }

                public void failed(String reason) {
                    loading = false;
                    failed = true;
                    message = reason;
                    changed.setValue(true);
                }
            });
        }
    }
}
