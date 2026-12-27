package com.example.finalproject.listening;

import android.app.Application;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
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

public class ListeningMultiIntro extends AppCompatActivity {
    static final String EXTRA_FULL = "listeningFull";
    private final CheckBox[] selected = new CheckBox[5];
    private final LinearLayout[] cards = new LinearLayout[5];
    private final ListeningSetupUi.Quantity[] fields = new ListeningSetupUi.Quantity[5];
    private boolean full;
    private CompoundButton replay;
    private TextView total, totalLabel, start, status;
    private MultiState model;
    private ListeningSetupUi ui;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        model = new ViewModelProvider(this).get(MultiState.class);
        full = getIntent().getBooleanExtra(EXTRA_FULL, false);
        ui = new ListeningSetupUi(this, R.layout.activity_listening_multi);
        ui.setHeader(getString(full ? R.string.listening_full_heading : R.string.listening_mixed_heading),
                full ? R.string.listening_full_details : R.string.listening_choose_mixed);
        ui.bindInfo(full ? getString(R.string.listening_hint_full)
                : getString(R.string.listening_hint_mixed));

        replay = findViewById(R.id.listeningAllowReplay);
        replay.setChecked(state == null || state.getBoolean(ListeningIntro.EXTRA_REPLAY, true));
        total = findViewById(R.id.listeningMultiTotal);
        totalLabel = findViewById(R.id.b5TotalLabel);
        start = findViewById(R.id.btnStartListening);
        status = findViewById(R.id.tvIntroStatus);
        LinearLayout parts = findViewById(R.id.listeningMultiParts);
        for (int part = 1; part <= 4; part++) addPart(ui, parts, part, state);
        model.changed.observe(this, ignored -> render());
        render();
    }

    private void addPart(ListeningSetupUi ui, LinearLayout list, int part, Bundle state) {
        LinearLayout card = ui.vertical();
        LinearLayout row = ui.partCard(part, 61);
        card.addView(row);
        ui.addSpaced(list, card);
        card.setBackgroundResource(R.drawable.b5_card);
        if (full) return;

        cards[part] = card;
        CheckBox box = new CheckBox(this);
        box.setContentDescription(getString(R.string.listening_select_part, part));
        box.setButtonTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{getColor(R.color.b5_accent), getColor(R.color.b5_muted)}));
        box.setTag("selectedPart" + part);
        box.setChecked(state != null && state.getBoolean("selected" + part));
        row.addView(box, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        String initial = String.valueOf(ListeningAttempt.unitLimit(part));
        if (state != null) initial = state.getString("count" + part, initial);
        ListeningSetupUi.Quantity quantity = new ListeningSetupUi.Quantity(ui, part, initial, this::render);
        card.addView(quantity.view);
        selected[part] = box;
        fields[part] = quantity;
        ui.interaction(row);
        row.setOnClickListener(view -> { if (box.isEnabled()) box.toggle(); });
        box.setOnCheckedChangeListener((button, checked) -> {
            if (!checked && quantity.input.hasFocus()) {
                quantity.input.clearFocus();
                androidx.core.view.WindowInsetsControllerCompat controller =
                        androidx.core.view.ViewCompat.getWindowInsetsController(card);
                if (controller != null) controller.hide(androidx.core.view.WindowInsetsCompat.Type.ime());
            }
            render();
        });
    }

    private void render() {
        boolean busy = model.loading || model.pending != null;
        int[] counts = new int[5];
        int parts = 0, questions = 0;
        boolean valid = true;
        for (int part = 1; part <= 4; part++) {
            if (full) {
                counts[part] = ListeningAttempt.unitLimit(part);
            } else {
                boolean checked = selected[part].isChecked();
                selected[part].setEnabled(!busy);
                cards[part].setBackgroundResource(checked ? R.drawable.b5_active : R.drawable.b5_card);
                ListeningSetupUi.Quantity field = fields[part];
                field.view.setVisibility(checked ? View.VISIBLE : View.GONE);
                boolean unitValid = field.render(part, ListeningAttempt.catalogLimit(part), checked && !busy, checked);
                if (!checked) continue;
                valid &= unitValid;
                if (unitValid) counts[part] = field.value();
            }
            parts++;
            questions += ListeningSetupUi.questions(part, counts[part]);
        }
        totalLabel.setText(full ? getString(R.string.listening_total) : getString(R.string.listening_parts_selected, parts));
        total.setText(valid ? ui.questionCount(questions) : getString(R.string.listening_check_count));
        status.setText(model.message);
        status.setVisibility(model.message.isEmpty() ? View.GONE : View.VISIBLE);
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
            Toast.makeText(this, getString(R.string.listening_open_failed), Toast.LENGTH_LONG).show();
        }
        render();
    }

    @Override protected void onPostResume() {
        super.onPostResume();
        render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean(ListeningIntro.EXTRA_REPLAY, replay.isChecked());
        if (!full) {
            for (int part = 1; part <= 4; part++) {
                out.putBoolean("selected" + part, selected[part].isChecked());
                out.putString("count" + part, fields[part].input.getText().toString());
            }
        }
        super.onSaveInstanceState(out);
    }

    public static final class MultiState extends AndroidViewModel {
        public MultiState(Application application) { super(application); }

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
            message = getApplication().getString(R.string.listening_loading_questions);
            changed.setValue(true);
            repository.loadMulti(counts, new Random(), new ListeningRepository.AttemptCallback() {
                public void loaded(ListeningAttempt attempt) {
                    loading = false;
                    message = "";
                    pending = attempt;
                    changed.setValue(true);
                }

                public void failed(int reason, int part) {
                    loading = false;
                    failed = true;
                    String detail = getApplication().getString(reason);
                    message = part == 0 ? detail
                            : getApplication().getString(R.string.listening_part_error, part, detail);
                    changed.setValue(true);
                }
            });
        }
    }
}
