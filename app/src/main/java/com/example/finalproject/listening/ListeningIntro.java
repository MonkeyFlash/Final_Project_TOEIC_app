package com.example.finalproject.listening;

import android.app.Application;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModelProvider;

import com.example.finalproject.R;

import java.io.IOException;
import java.util.Random;

public class ListeningIntro extends AppCompatActivity {
    static final String EXTRA_REPLAY = "allowReplay";

    private IntroState model;
    private int part;
    private TextView status;
    private TextView start;
    private CompoundButton replay;

    public static String partName(int part) {
        String[] names = {"", "Photographs", "Question–Response", "Conversations", "Talks"};
        return part >= 1 && part <= 4 ? "Part " + part + " · " + names[part] : "Listening";
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        part = getIntent().getIntExtra("part", 0);
        if (part < 1 || part > 4) { finish(); return; }

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_listening_intro);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        findViewById(R.id.btnBack).setOnClickListener(view -> finish());

        ((TextView) findViewById(R.id.listeningIntroPageTitle)).setText(R.string.listening_home_title);
        ((TextView) findViewById(R.id.listeningIntroTitle)).setText(
                getString(R.string.listening_intro_title, part));
        ((TextView) findViewById(R.id.listeningIntroDetails)).setText(partDetails(part));
        ((TextView) findViewById(R.id.listeningIntroSkills)).setText(partSkills(part));
        ((TextView) findViewById(R.id.listeningIntroInstructions)).setText(partInstructions(part));
        ((TextView) findViewById(R.id.listeningIntroCount)).setText(countLabel(part));

        model = new ViewModelProvider(this).get(IntroState.class);
        status = findViewById(R.id.tvIntroStatus);
        start = findViewById(R.id.btnStartListening);
        replay = findViewById(R.id.listeningAllowReplay);
        replay.setChecked(state == null || state.getBoolean(EXTRA_REPLAY, true));
        findViewById(R.id.btnRetryListening).setOnClickListener(view -> model.load(part, true));
        start.setOnClickListener(view -> prepare());
        model.changed.observe(this, ignored -> render());
        if (!model.requested) model.load(part, false);
        render();
    }

    private String partDetails(int selectedPart) {
        switch (selectedPart) {
            case 1: return getString(R.string.listening_intro_details_p1);
            case 2: return getString(R.string.listening_intro_details_p2);
            case 3: return getString(R.string.listening_intro_details_p3);
            default: return getString(R.string.listening_intro_details_p4);
        }
    }

    private String partSkills(int selectedPart) {
        switch (selectedPart) {
            case 1: return getString(R.string.listening_intro_skills_p1);
            case 2: return getString(R.string.listening_intro_skills_p2);
            case 3: return getString(R.string.listening_intro_skills_p3);
            default: return getString(R.string.listening_intro_skills_p4);
        }
    }

    private String partInstructions(int selectedPart) {
        switch (selectedPart) {
            case 1: return getString(R.string.listening_intro_instructions_p1);
            case 2: return getString(R.string.listening_intro_instructions_p2);
            case 3: return getString(R.string.listening_intro_instructions_p3);
            default: return getString(R.string.listening_intro_instructions_p4);
        }
    }

    private String countLabel(int selectedPart) {
        int units = ListeningAttempt.unitLimit(selectedPart);
        int questions = ListeningSetupUi.questions(selectedPart, units);
        if (selectedPart < 3) return getString(R.string.listening_intro_count_questions, questions);
        return getString(R.string.listening_intro_count_passages, units, questions);
    }

    private void render() {
        boolean hasCatalog = model.catalog != null && !model.catalog.entries.isEmpty();
        boolean busy = model.loading || model.preparing || model.pending != null;
        replay.setEnabled(!busy);
        start.setEnabled(hasCatalog && !busy);
        status.setText(model.message);
        status.setVisibility(model.message.isEmpty() ? View.GONE : View.VISIBLE);
        findViewById(R.id.btnRetryListening).setVisibility(model.retryAvailable ? View.VISIBLE : View.GONE);
        if (model.pending != null && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                && !isFinishing()) launchAttempt();
    }

    private void prepare() {
        if (start.isEnabled()) model.prepare(part, replay.isChecked());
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
            model.message = getString(R.string.listening_open_failed);
            status.setText(model.message);
            status.setVisibility(View.VISIBLE);
        }
    }

    @Override protected void onPostResume() {
        super.onPostResume();
        if (model != null) render();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        if (replay != null) out.putBoolean(EXTRA_REPLAY, replay.isChecked());
        super.onSaveInstanceState(out);
    }

    private static String getMessage(Application app, int resource) {
        return app.getString(resource);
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
            message = getMessage(getApplication(), R.string.listening_loading_catalog);
            changed.setValue(true);
            ListeningRepository.CatalogCallback callback = new ListeningRepository.CatalogCallback() {
                public void loaded(ListeningRepository.Catalog result) {
                    catalog = result;
                    loading = false;
                    retryTimedOut = false;
                    cancelRetry = null;
                    retryAvailable = result.entries.isEmpty();
                    message = retryAvailable ? getMessage(getApplication(), R.string.listening_invalid_catalog) : "";
                    changed.setValue(true);
                }

                public void failed(int reason) { fail(reason, false); }
                public void timedOut(int reason) { fail(reason, true); }
            };
            if (retry) cancelRetry = repository.retryCatalog(part, retryTimedOut, callback);
            else repository.loadCatalog(part, callback);
        }

        void prepare(int part, boolean replay) {
            if (loading || preparing || catalog == null || catalog.entries.isEmpty() || pending != null) return;
            preparing = true;
            retryAvailable = false;
            attemptReplay = replay;
            message = getMessage(getApplication(), R.string.listening_loading_questions);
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
            repository.loadRandom(catalog, ListeningAttempt.unitLimit(part), new Random(), callback);
        }

        private void fail(int reason, boolean timedOut) {
            cancelRetry = null;
            retryTimedOut = timedOut;
            loading = false;
            preparing = false;
            retryAvailable = true;
            message = getMessage(getApplication(), reason);
            changed.setValue(true);
        }

        @Override protected void onCleared() {
            if (cancelRetry != null) cancelRetry.run();
        }
    }
}
