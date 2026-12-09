package com.example.finalproject;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.example.finalproject.listening.ListeningAttempt;
import com.example.finalproject.listening.ListeningCatalogEntry;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.graphics.Insets;
import com.example.finalproject.listening.ListeningRepository;
import com.example.finalproject.listening.ListeningSession;

public class ListeningIntro extends AppCompatActivity {
    private static final String STATE_AWAITING_RANDOM_RETURN = "awaitingRandomReturn";
    private final ListeningRepository repository = new ListeningRepository();
    private ListeningRepository.Catalog catalog;
    private ListeningAttempt prepared;
    private String preparedId;
    private View browse;
    private boolean loading;
    private boolean awaitingRandomReturn;
    private Runnable cancelCatalogRetry;
    private boolean catalogRetryTimedOut;
    private int part;
    private TextView status, start;

    public static String partName(int part) {
        String[] names = {"", "Photographs", "Question–Response", "Conversations", "Talks"};
        return part >= 1 && part <= 4 ? "Part " + part + " · " + names[part] : "Listening";
    }

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_listening_intro);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        part = getIntent().getIntExtra("part", 0);
        if (part < 1 || part > 4) { finish(); return; }
        ((TextView) findViewById(R.id.tvIntroPart)).setText(partName(part));
        String description = part == 1 ? "Nghe bốn mô tả và chọn câu phù hợp với ảnh. Trong lúc làm bài chỉ hiện A–D."
                : part == 2 ? "Nghe câu hỏi và ba phản hồi, chọn A, B hoặc C. Trong lúc làm bài không hiện nội dung lời thoại."
                : "Nghe " + (part == 3 ? "hội thoại" : "bài nói") + " và trả lời ba câu hỏi. Audio được giữ nguyên khi chuyển câu trong cùng bộ.";
        ((TextView) findViewById(R.id.tvIntroDescription)).setText(description);
        status = findViewById(R.id.tvIntroStatus);
        start = findViewById(R.id.btnStartListening);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        findViewById(R.id.btnRetryListening).setOnClickListener(v -> load(true));
        browse = findViewById(R.id.btnBrowseListening);
        browse.setOnClickListener(v -> showCatalog());
        start.setOnClickListener(v -> {
            if (preparedId != null) open(preparedId);
        });
        if (savedInstanceState != null) {
            awaitingRandomReturn = savedInstanceState.getBoolean(STATE_AWAITING_RANDOM_RETURN);
            prepared = ListeningAttempt.read(this, savedInstanceState);
            if (prepared != null && prepared.isValid() && prepared.part == part) {
                preparedId = savedInstanceState.getString(ListeningAttempt.EXTRA_ID);
            }
        }
        load(false);
    }

    private void load(boolean retry) {
        if (loading) return;
        loading = true;
        start.setEnabled(preparedId != null);
        if (preparedId == null) {
            start.setText("Đang tải…");
            status.setText("Đang tải bài nghe từ Firestore…");
        } else {
            showPrepared();
        }
        browse.setEnabled(false);
        findViewById(R.id.btnRetryListening).setVisibility(View.GONE);
        ListeningRepository.CatalogCallback callback = new ListeningRepository.CatalogCallback() {
            public void loaded(ListeningRepository.Catalog result) {
                if (isFinishing() || isDestroyed()) return;
                cancelCatalogRetry = null;
                loading = false;
                catalogRetryTimedOut = false;
                catalog = result;
                restoreButtons();
                if (preparedId != null) return;
                if (result.serverEmpty) {
                    start.setText("Chưa có bài nghe");
                    status.setText("Chưa có bài luyện tập cho Part này.");
                    findViewById(R.id.btnRetryListening).setVisibility(View.VISIBLE);
                    return;
                }
                // A restored snapshot can be opened before this catalog finishes loading.
                if (!awaitingRandomReturn) prepareRandom();
            }

            public void failed(String message) {
                finishWithError(message, false);
            }

            public void timedOut(String message) {
                finishWithError(message, true);
            }

            private void finishWithError(String message, boolean timedOut) {
                if (isFinishing() || isDestroyed()) return;
                cancelCatalogRetry = null;
                loading = false;
                catalogRetryTimedOut = timedOut;
                restoreButtons();
                showLoadError(message);
            }
        };
        if (retry) cancelCatalogRetry = repository.retryCatalog(part, catalogRetryTimedOut, callback);
        else repository.loadCatalog(part, callback);
    }

    private void prepareRandom() {
        if (catalog.entries.isEmpty()) {
            showLoadError(ListeningRepository.INVALID_CATALOG);
            return;
        }
        loading = true;
        restoreButtons();
        status.setText("Đang tải câu hỏi cho lượt luyện ngẫu nhiên…");
        start.setText("Đang tải…");
        findViewById(R.id.btnRetryListening).setVisibility(View.GONE);
        repository.loadRandom(catalog, new Random(), new ListeningRepository.AttemptCallback() {
            @Override public void loaded(ListeningAttempt attempt) {
                if (isFinishing() || isDestroyed()) return;
                loading = false;
                prepared = attempt;
                preparedId = save(attempt);
                restoreButtons();
                if (preparedId != null) showPrepared();
                else showLoadError("Không lưu được lượt luyện trên thiết bị.");
            }

            @Override public void failed(String message) {
                if (isFinishing() || isDestroyed()) return;
                loading = false;
                restoreButtons();
                showLoadError(message);
            }
        });
    }

    @Override protected void onDestroy() {
        if (cancelCatalogRetry != null) cancelCatalogRetry.run();
        super.onDestroy();
    }

    private void showLoadError(String message) {
        if (preparedId == null) {
            status.setText(message);
            start.setText("Chưa tải được bài nghe");
        } else Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        findViewById(R.id.btnRetryListening).setVisibility(View.VISIBLE);
    }

    private void showCatalog() {
        if (loading || catalog == null || catalog.entries.isEmpty()) return;
        List<ListeningCatalogEntry> entries = catalog.entries;
        String[] labels = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) labels[i] = entries.get(i).label;
        new AlertDialog.Builder(this).setTitle("Chọn bài nghe")
                .setItems(labels, (dialog, which) -> openUnit(entries.get(which)))
                .setNegativeButton("Đóng", null).show();
    }

    private void openUnit(ListeningCatalogEntry entry) {
        loading = true;
        restoreButtons();
        repository.loadUnit(entry, new ListeningRepository.Callback() {
            public void loaded(ListeningSession unit) {
                if (isFinishing() || isDestroyed()) return;
                loading = false;
                restoreButtons();
                String id = save(new ListeningAttempt(part, Collections.singletonList(unit)));
                if (id != null) open(id);
            }
            public void failed(String message) {
                if (isFinishing() || isDestroyed()) return;
                loading = false;
                restoreButtons();
                Toast.makeText(ListeningIntro.this, message, Toast.LENGTH_LONG).show();
                findViewById(R.id.btnRetryListening).setVisibility(View.VISIBLE);
            }
        });
    }

    private void restoreButtons() {
        browse.setEnabled(!loading && catalog != null && !catalog.entries.isEmpty());
        start.setEnabled(!loading && preparedId != null);
    }

    private String save(ListeningAttempt attempt) {
        try {
            return attempt.save(this);
        } catch (IOException error) {
            Toast.makeText(this, "Không lưu được lượt luyện trên thiết bị.", Toast.LENGTH_LONG).show();
            return null;
        }
    }

    private void open(String id) {
        if (id.equals(preparedId)) {
            start.setEnabled(false);
            preparedId = null;
            prepared = null;
            awaitingRandomReturn = true;
        }
        startActivity(new Intent(this, ListeningLearn.class).putExtra(ListeningAttempt.EXTRA_ID, id));
    }

    @Override protected void onResume() {
        super.onResume();
        if (awaitingRandomReturn) {
            awaitingRandomReturn = false;
            if (!loading && catalog != null && !catalog.serverEmpty) prepareRandom();
        }
    }

    private void showPrepared() {
        String count = part >= 3 ? prepared.unitCount() + " bộ · " : "";
        status.setText("Luyện ngẫu nhiên: " + count + prepared.questionCount() + " câu");
        start.setText("Bắt đầu luyện ngẫu nhiên");
        start.setEnabled(true);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString(ListeningAttempt.EXTRA_ID, preparedId);
        out.putBoolean(STATE_AWAITING_RANDOM_RETURN, awaitingRandomReturn);
        super.onSaveInstanceState(out);
    }
}
