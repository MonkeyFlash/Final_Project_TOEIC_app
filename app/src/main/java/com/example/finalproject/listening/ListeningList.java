package com.example.finalproject.listening;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.finalproject.R;

public class ListeningList extends AppCompatActivity {
    private ListeningStats stats;
    private TextView performance, accuracy;
    private final ListeningStats.Observer renderStats = (correct, total) -> {
        long percent = total == 0 ? 0 : (long) (100.0 * correct / total);
        performance.setText(getString(R.string.listening_correct_total, correct, total));
        accuracy.setText(getString(R.string.listening_accuracy_value, percent));
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ListeningSetupUi ui = new ListeningSetupUi(this, R.layout.list_listening_activity);
        ui.setHeader(getString(R.string.listening_practice_title), R.string.listening_practice_subtitle);
        android.widget.ImageView art = findViewById(R.id.practiceHeaderArt);
        art.setImageResource(R.drawable.b5_hero_art);
        art.setVisibility(View.VISIBLE);
        LinearLayout modes = findViewById(R.id.b5Modes);
        addMode(ui, modes, R.id.listeningByPart, 0, R.drawable.b5_layers,
                getString(R.string.listening_by_part), getString(R.string.listening_by_part_detail),
                () -> startActivity(new Intent(this, ListeningParts.class)));
        addMode(ui, modes, R.id.listeningCombined, 1, R.drawable.b5_mix,
                getString(R.string.listening_mixed_heading), getString(R.string.listening_mixed_detail), () -> openMulti(false));
        addMode(ui, modes, R.id.listeningFull, 2, R.drawable.b5_full,
                getString(R.string.listening_full_heading), getString(R.string.listening_full_details), () -> openMulti(true));

        LinearLayout structure = findViewById(R.id.b5Structure);
        structure.setBackgroundResource(R.drawable.b5_card);
        structure.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        structure.addView(ui.text(getString(R.string.listening_structure), 13, R.color.b5_text, true));
        LinearLayout meter = new LinearLayout(this);
        LinearLayout legend = new LinearLayout(this);
        structure.addView(meter);
        structure.addView(legend);
        for (int part = 1; part <= 4; part++) {
            int count = ListeningSetupUi.questions(part, ListeningAttempt.unitLimit(part));
            int color = ListeningSetupUi.PART_COLOR[part - 1];
            View band = new View(this);
            band.setBackground(ui.fill(color, 6));
            LinearLayout.LayoutParams segment = new LinearLayout.LayoutParams(0, ui.dp(5), count);
            segment.setMargins(0, ui.dp(8), ui.dp(3), ui.dp(6));
            meter.addView(band, segment);
            TextView caption = ui.text(getString(R.string.listening_structure_count, part, count), 11, color, true);
            legend.addView(caption, new LinearLayout.LayoutParams(0, -2, 1));
        }

        LinearLayout statsRow = findViewById(R.id.b5Stats);
        statsRow.setBackgroundResource(R.drawable.b5_card);
        statsRow.setElevation(ui.dp(2));
        LinearLayout.LayoutParams statsSpace = (LinearLayout.LayoutParams) statsRow.getLayoutParams();
        statsSpace.topMargin = ui.dp(12);
        statsRow.setPadding(ui.dp(12), ui.dp(10), ui.dp(12), ui.dp(10));
        LinearLayout counters = new LinearLayout(this);
        performance = addCounter(ui, counters, R.id.tvTotalQuestions, getString(R.string.listening_correct_answers));
        accuracy = addCounter(ui, counters, R.id.tvAccuracy, getString(R.string.listening_accuracy));
        statsRow.addView(counters);
        stats = ListeningStats.get(this);
    }

    private TextView addCounter(ListeningSetupUi ui, LinearLayout counters, int id, String label) {
        LinearLayout column = ui.vertical();
        column.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        TextView value = ui.text("", 19, R.color.b5_accent, true);
        value.setId(id);
        column.addView(value);
        column.addView(ui.text(label, 11, R.color.b5_muted, false));
        counters.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
        return value;
    }

    private void addMode(ListeningSetupUi ui, LinearLayout parent, int id, int palette,
                         int icon, String title, String detail, Runnable action) {
        LinearLayout row = ui.card(palette, icon, null, title, detail, 81);
        row.setId(id);
        row.setBackgroundResource(R.drawable.b5_card);
        ui.arrow(row);
        ui.interaction(row);
        row.setOnClickListener(v -> action.run());
        ui.addSpaced(parent, row);
    }

    private void openMulti(boolean full) {
        startActivity(new Intent(this, ListeningMultiIntro.class).putExtra(ListeningMultiIntro.EXTRA_FULL, full));
    }

    @Override protected void onStart() {
        super.onStart();
        stats.observe(renderStats);
    }

    @Override protected void onStop() {
        stats.remove(renderStats);
        super.onStop();
    }
}
