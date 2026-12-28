package com.example.finalproject.listening;

import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.OneShotPreDrawListener;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.finalproject.R;

final class ListeningSetupUi {
    static final int[] PART_ICON = {R.drawable.b5_photo, R.drawable.b5_answer,
            R.drawable.b5_talk, R.drawable.b5_speech};
    static final int[] PART_COLOR = {R.color.b5_p1, R.color.b5_p2, R.color.b5_p3, R.color.b5_p4};
    private static final int[] PART_TINT = {R.color.b5_t1, R.color.b5_t2, R.color.b5_t3, R.color.b5_t4};
    private static final int[] NAMES = {R.string.listening_p1_name, R.string.listening_p2_name,
            R.string.listening_p3_name, R.string.listening_p4_name};

    final AppCompatActivity activity;

    ListeningSetupUi(AppCompatActivity activity, int layout) {
        this.activity = activity;
        WindowCompat.enableEdgeToEdge(activity.getWindow());
        activity.setContentView(layout);
        View root = activity.findViewById(R.id.main);
        View total = activity.findViewById(R.id.listeningMultiTotal);
        View footer = activity.findViewById(R.id.b5Footer);
        int footerTop = footer == null ? 0 : footer.getPaddingTop();
        int footerBottom = footer == null ? 0 : footer.getPaddingBottom();
        View header = activity.findViewById(R.id.practiceHeader);
        ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            boolean keyboardOpen = ime.bottom > bars.bottom;
            boolean landscapeEditing = footer != null && keyboardOpen
                    && activity.getResources().getConfiguration().orientation
                    == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
            header.setVisibility(landscapeEditing ? View.GONE : View.VISIBLE);
            if (total != null) ((View) total.getParent()).setVisibility(landscapeEditing ? View.GONE : View.VISIBLE);
            if (footer != null) {
                footer.setPaddingRelative(footer.getPaddingStart(), keyboardOpen ? dp(4) : footerTop,
                        footer.getPaddingEnd(), keyboardOpen ? dp(4) : footerBottom);
            }

            int bottom = Math.max(bars.bottom, ime.bottom);
            boolean keyboardResized = keyboardOpen && bottom != view.getPaddingBottom();
            view.setPadding(bars.left, bars.top, bars.right, bottom);
            if (keyboardResized && view.findFocus() instanceof EditText) {
                OneShotPreDrawListener.add(view, () -> {
                    View field = view.findFocus();
                    if (field instanceof EditText) {
                        field.requestRectangleOnScreen(new Rect(0, 0, field.getWidth(), field.getHeight()), true);
                    }
                });
            }
            return insets;
        });
        activity.findViewById(R.id.btnBack).setOnClickListener(view -> activity.finish());
        androidx.appcompat.widget.AppCompatButton start = activity.findViewById(R.id.btnStartListening);
        if (start != null) {
            start.setSupportBackgroundTintList(null);
            start.setBackgroundTintList(null);
            start.setStateListAnimator(null);
        }
        SwitchCompat replay = activity.findViewById(R.id.listeningAllowReplay);
        if (replay != null) {
            int[][] states = {{android.R.attr.state_checked}, {}};
            replay.setThumbTintList(new ColorStateList(states,
                    new int[]{0xffffffff, activity.getColor(R.color.b5_muted)}));
            replay.setTrackTintList(new ColorStateList(states,
                    new int[]{activity.getColor(R.color.b5_button), activity.getColor(R.color.b5_line)}));
        }
    }

    void setHeader(String title, int subtitle) {
        ((TextView) activity.findViewById(R.id.practiceHeaderTitle)).setText(title);
        TextView description = activity.findViewById(R.id.practiceHeaderSubtitle);
        description.setText(subtitle);
        description.setVisibility(View.VISIBLE);
        View header = activity.findViewById(R.id.practiceHeader);
        ViewGroup.LayoutParams headerParams = header.getLayoutParams();
        boolean picker = activity.findViewById(R.id.b5PartRows) != null;
        boolean setup = activity.findViewById(R.id.btnStartListening) != null;
        int headerHeight = picker ? 155 : setup ? 56 : 110;
        if (setup) description.setVisibility(View.GONE);
        headerParams.height = dp(headerHeight);
        header.setLayoutParams(headerParams);
        TextView titleView = activity.findViewById(R.id.practiceHeaderTitle);
        titleView.setTextSize(picker ? 23 : setup ? 16 : 17);
        if (!setup) description.setTextSize(picker ? 16 : 14);
    }

    static String partTitle(android.content.Context context, int part) {
        return context.getString(R.string.listening_part_title, part, context.getString(NAMES[part - 1]));
    }

    int dp(int n) {
        return Math.round(n * activity.getResources().getDisplayMetrics().density);
    }

    static int questions(int part, int count) {
        return count * (part < 3 ? 1 : 3);
    }

    String questionCount(int count) {
        return activity.getResources().getQuantityString(R.plurals.listening_question_count, count, count);
    }

    String countLabel(int part, int count) {
        if (part < 3) return questionCount(count);
        String passages = activity.getResources().getQuantityString(R.plurals.listening_passage_count, count, count);
        return activity.getString(R.string.listening_passage_question_count, passages, questionCount(questions(part, count)));
    }

    TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(activity.getColor(color));
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    GradientDrawable fill(int resource, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(activity.getColor(resource));
        bg.setCornerRadius(dp(radius));
        return bg;
    }

    private GradientDrawable gradientBadge(int palette) {
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{activity.getColor(PART_COLOR[palette]), activity.getColor(R.color.b5_button)});
        bg.setCornerRadius(dp(13));
        return bg;
    }

    void addSpaced(LinearLayout parent, View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        parent.addView(view, params);
    }

    void bindInfo(String detail) {
        activity.findViewById(R.id.listeningInfo).setOnClickListener(view ->
                new AlertDialog.Builder(activity).setTitle(R.string.listening_allow_replay)
                        .setMessage(activity.getString(R.string.listening_replay_explanation, detail))
                        .setPositiveButton(R.string.listening_close, null).show());
    }

    void interaction(View row) {
        android.util.TypedValue ripple = new android.util.TypedValue();
        activity.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        row.setForeground(activity.getDrawable(ripple.resourceId));
        row.setFocusable(true);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    LinearLayout card(int palette, int icon, String eyebrow, String title, String detail, int height) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(height));
        row.setPadding(dp(12), dp(12), dp(12), dp(12));
        row.setElevation(dp(2));
        LinearLayout badge = vertical();
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(eyebrow == null ? fill(PART_TINT[palette], 13) : gradientBadge(palette));
        row.addView(badge, new LinearLayout.LayoutParams(dp(eyebrow == null ? 56 : 75),
                dp(eyebrow == null ? 56 : 100)));
        if (eyebrow != null) {
            TextView label = text("PART", 14, android.R.color.white, true);
            label.setGravity(Gravity.CENTER);
            badge.addView(label);
            TextView number = text(String.valueOf(palette + 1), 32, android.R.color.white, true);
            number.setGravity(Gravity.CENTER);
            badge.addView(number);
            ImageView illustration = new ImageView(activity);
            illustration.setImageResource(icon);
            illustration.setColorFilter(activity.getColor(PART_COLOR[palette]));
            illustration.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams iconSpace = new LinearLayout.LayoutParams(dp(35), dp(35));
            iconSpace.setMarginStart(dp(12));
            row.addView(illustration, iconSpace);
        } else {
            ImageView illustration = new ImageView(activity);
            illustration.setImageResource(icon);
            illustration.setColorFilter(activity.getColor(PART_COLOR[palette]));
            illustration.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            badge.addView(illustration, new LinearLayout.LayoutParams(dp(28), dp(28)));
        }

        LinearLayout copy = vertical();
        LinearLayout.LayoutParams space = new LinearLayout.LayoutParams(0, -2, 1);
        space.setMarginStart(dp(eyebrow == null ? 12 : 16));
        row.addView(copy, space);
        copy.addView(text(title, 16, R.color.b5_text, true));
        copy.addView(text(detail, 12, R.color.b5_muted, false));
        return row;
    }

    LinearLayout partCard(int part, int height) {
        return card(part - 1, PART_ICON[part - 1], activity.getString(R.string.listening_part_number, part),
                activity.getString(NAMES[part - 1]),
                countLabel(part, ListeningAttempt.unitLimit(part)), height);
    }

    void arrow(LinearLayout row) {
        ImageView arrow = new ImageView(activity);
        arrow.setImageResource(R.drawable.b5_next);
        arrow.setColorFilter(activity.getColor(R.color.b5_muted));
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(arrow, new LinearLayout.LayoutParams(dp(19), dp(19)));
    }

    static final class Quantity {
        final LinearLayout view;
        final EditText input;
        private final ImageButton minus, plus;
        private final TextView label;
        private int max;

        Quantity(ListeningSetupUi ui, int part, String value, Runnable changed) {
            max = ListeningAttempt.catalogLimit(part);
            view = new LinearLayout(ui.activity);
            view.setGravity(Gravity.CENTER_VERTICAL);
            view.setPadding(ui.dp(10), ui.dp(2), ui.dp(8), ui.dp(5));
            label = ui.text("", 12, R.color.b5_muted, true);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            view.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            LinearLayout stepper = new LinearLayout(ui.activity);
            stepper.setGravity(Gravity.CENTER_VERTICAL);
            stepper.setBackgroundResource(R.drawable.b5_card);
            view.addView(stepper);
            minus = button(ui, stepper, R.drawable.b5_minus, ui.activity.getString(part < 3 ? R.string.listening_decrease_questions
                    : R.string.listening_decrease_passages, part));
            input = new EditText(ui.activity);
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_NUMBER);
            input.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_FULLSCREEN);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
            input.setTextColor(ui.activity.getColor(R.color.b5_text));
            input.setBackground(null);
            input.setPadding(0, 0, 0, 0);
            input.setGravity(Gravity.CENTER);
            input.setSelectAllOnFocus(true);
            input.setTextSize(15);
            input.setContentDescription(ui.activity.getString(part < 3 ? R.string.listening_part_question_count
                    : R.string.listening_part_passage_count, part));
            input.setTag("unitsPart" + part);
            input.setText(value);
            stepper.addView(input, new LinearLayout.LayoutParams(ui.dp(44), ui.dp(48)));
            plus = button(ui, stepper, R.drawable.b5_add, ui.activity.getString(part < 3 ? R.string.listening_increase_questions
                    : R.string.listening_increase_passages, part));
            minus.setOnClickListener(v -> input.setText(String.valueOf(Math.max(1, value() - 1))));
            plus.setOnClickListener(v -> input.setText(String.valueOf(Math.min(max, value() + 1))));
            input.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                public void onTextChanged(CharSequence s, int start, int before, int count) { changed.run(); }
                public void afterTextChanged(Editable s) {}
            });
        }

        private ImageButton button(ListeningSetupUi ui, LinearLayout parent, int icon, String description) {
            ImageButton button = new ImageButton(ui.activity);
            button.setImageResource(icon);
            button.setImageTintList(ColorStateList.valueOf(ui.activity.getColor(R.color.b5_accent)));
            button.setBackgroundResource(android.R.color.transparent);
            ui.interaction(button);
            button.setContentDescription(description);
            parent.addView(button, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
            return button;
        }

        int value() {
            try { return Integer.parseInt(input.getText().toString()); }
            catch (NumberFormatException error) { return 0; }
        }

        boolean render(int part, int limit, boolean editable, boolean validate) {
            max = limit;
            int number = value();
            boolean valid = number >= 1 && number <= limit;
            label.setText(input.getContext().getString(part < 3 ? R.string.listening_question_limit
                    : R.string.listening_passage_limit, limit));
            input.setEnabled(editable);
            minus.setEnabled(editable && number > 1);
            plus.setEnabled(editable && number < limit);
            minus.setAlpha(minus.isEnabled() ? 1f : .4f);
            plus.setAlpha(plus.isEnabled() ? 1f : .4f);
            String error = validate && !valid ? input.getContext().getString(R.string.listening_count_error, limit) : null;
            if (!android.text.TextUtils.equals(error, input.getError())) input.setError(error);
            return valid;
        }
    }
}
