package com.example.finalproject.listening;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.finalproject.R;

public class ListeningParts extends AppCompatActivity {
    private static final int[] PART_ITEMS = {R.id.itemPart1, R.id.itemPart2, R.id.itemPart3, R.id.itemPart4};
    private ListeningStats stats;
    private TextView performance;
    private TextView accuracy;
    private final ListeningStats.Observer renderStats = (correct, total) -> {
        performance.setText(getString(R.string.listening_correct_total, correct, total));
        long percent = total == 0 ? 0 : (long) (100.0 * correct / total);
        accuracy.setText(getString(R.string.listening_accuracy_value, percent));
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ListeningSetupUi ui = new ListeningSetupUi(this, R.layout.activity_listening_parts);
        ui.setHeader(getString(R.string.listening_choose_part), R.string.listening_choose_part_detail);
        LinearLayout statsCard = findViewById(R.id.b5Stats);
        statsCard.addView(counter(ui, R.id.tvTotalQuestions, R.string.listening_correct_answers));
        View divider = new View(this);
        divider.setBackgroundColor(getColor(R.color.b5_line));
        statsCard.addView(divider, new LinearLayout.LayoutParams(ui.dp(1), ui.dp(60)));
        statsCard.addView(counter(ui, R.id.tvAccuracy, R.string.listening_accuracy));
        stats = ListeningStats.get(this);
        LinearLayout rows = findViewById(R.id.b5PartRows);
        for (int i = 0; i < PART_ITEMS.length; i++) {
            int part = i + 1;
            LinearLayout row = ui.partCard(part, 112);
            row.setPadding(row.getPaddingLeft(), ui.dp(6), row.getPaddingRight(), ui.dp(6));
            row.setId(PART_ITEMS[i]);
            row.setBackgroundResource(R.drawable.bg_white_card);
            ui.arrow(row);
            ui.interaction(row);
            row.setOnClickListener(v -> startActivity(new Intent(this, ListeningIntro.class).putExtra("part", part)));
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
            rowParams.bottomMargin = ui.dp(8);
            rows.addView(row, rowParams);
        }
    }

    private LinearLayout counter(ListeningSetupUi ui, int id, int labelId) {
        LinearLayout column = ui.vertical();
        column.setGravity(Gravity.CENTER);
        TextView value = ui.text("", 25, R.color.b5_accent, true);
        value.setId(id);
        value.setGravity(Gravity.CENTER);
        if (id == R.id.tvTotalQuestions) performance = value; else accuracy = value;
        column.addView(value);
        TextView label = ui.text(getString(labelId), 14, R.color.b5_muted, false);
        label.setGravity(Gravity.CENTER);
        column.addView(label);
        column.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1));
        return column;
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
