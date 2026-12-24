package com.example.finalproject.listening;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.CoreMatchers.*;
import static org.junit.Assert.*;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.os.SystemClock;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.example.finalproject.R;
import com.example.finalproject.ui.MainActivity;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Source;

import org.json.JSONObject;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.HashSet;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

@RunWith(AndroidJUnit4.class)
public class ListeningYbmAvdTest {
    private static final String UNREACHABLE_AUDIO = "https://127.0.0.1:1/audio";

    @BeforeClass public static void configureLoopback() {
        FirebaseApp.getInstance().delete();
        FirebaseOptions options = new FirebaseOptions.Builder()
                .setProjectId("demo-listening-qa")
                .setApplicationId("1:10000000000:android:1234567890123abc")
                .setApiKey("AIzaSyLocalListeningQATestKey0000000000")
                .setStorageBucket("demo-listening-qa.appspot.com")
                .build();
        FirebaseApp.initializeApp(context(), options);
        FirebaseFirestore.getInstance().useEmulator("10.0.2.2", 18871);
        FirebaseAuth.getInstance().useEmulator("10.0.2.2", 18872);
    }

    @Test public void allFortyFullPartsAndRandomUseRealRepositoryAgainstLoopback() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("seededCatalog")));
        boolean reviewedSnapshot = Boolean.parseBoolean(InstrumentationRegistry.getArguments().getString("reviewedSnapshot"));
        int translated = 0;
        int reconstructed = 0;
        ListeningRepository repository = new ListeningRepository();
        for (int part = 1; part <= 4; part++) {
            final int selectedPart = part;
            ListeningRepository.Catalog catalog = readCatalog(repository, part);
            int count = ListeningAttempt.unitLimit(part);
            assertEquals(count * 10, catalog.entries.size());
            for (int number = 1; number <= 10; number++) {
                final int selectedTest = number;
                ListeningAttempt attempt = readAttempt(callback ->
                        repository.loadTest(catalog, selectedTest, callback));
                assertEquals(count, attempt.unitCount());
                assertEquals(count * attempt.questionsPerUnit(), attempt.questionCount());
                for (int i = 0; i < attempt.questionCount(); i++) {
                    ListeningSession unit = attempt.unitAt(i);
                    assertEquals(part, unit.part);
                    assertEquals(ListeningYbm.label(number), unit.ybmLabel());
                    assertEquals(firstQuestion(part, 0) + i, attempt.questionAt(i).questionNumber);
                    if (reviewedSnapshot && i % attempt.questionsPerUnit() == 0) {
                        JSONObject local = ListeningTranslations.lookup(context(), unit);
                        assertNotNull(unit.documentId, local);
                        assertFalse(local.getString("vi").trim().isEmpty());
                        boolean fromAudio = part == 2 && number == 8
                                && i + 7 >= 13 && i + 7 <= 21;
                        assertEquals(unit.documentId, fromAudio,
                                local.getString("source").contains("Phục dựng từ MP3 gốc"));
                        translated++;
                        if (fromAudio) reconstructed++;
                    }
                }
                android.util.Log.i("ListeningYbmQA", "Full P" + part + " test " + number
                        + " passed, questions=" + attempt.questionCount());
            }
            ListeningAttempt random = readAttempt(callback ->
                    repository.loadRandom(catalog, count + 1, new Random(selectedPart), callback));
            assertEquals(count + 1, random.unitCount());
            HashSet<String> ids = new HashSet<>();
            for (int i = 0; i < random.questionCount(); i += random.questionsPerUnit()) {
                assertTrue(ids.add(random.unitAt(i).documentId));
            }
            assertEquals(count + 1, ids.size());
            android.util.Log.i("ListeningYbmQA", "Random P" + part + " passed, units=" + ids.size());
        }
        if (reviewedSnapshot) {
            assertEquals(540, translated);
            assertEquals(9, reconstructed);
            android.util.Log.i("ListeningYbmQA", "540 local lookups matched, including 9 rebuilt from MP3");
        }
    }

    @Test public void fullTestSelectionAndRandomModeUseLoopbackCatalog() {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("seededCatalog")));
        Context context = context();
        Intent intro = new Intent(context, ListeningIntro.class).putExtra("part", 3);
        try (ActivityScenario<ListeningIntro> scenario = ActivityScenario.launch(intro)) {
            await(() -> onView(withId(R.id.btnStartListening)).check(matches(isEnabled())));
            onView(withId(R.id.listeningCountLabel)).check(matches(withText("13 đoạn · 39 câu")));
            onView(withId(R.id.listeningInfo)).perform(click());
            onView(withText(containsString("10 giây"))).check(matches(isDisplayed()));
            onView(withText("Đóng")).perform(click());
            onView(withId(R.id.listeningByTest)).perform(click());
            onView(withId(R.id.btnBrowseListening)).perform(click());
            onView(withText("Đề 01")).check(matches(isDisplayed()));
            screenshot("01-chon-de");
            onView(withText("Đề 08")).perform(click());
            scenario.recreate();
            onView(withId(R.id.btnBrowseListening)).check(matches(withText(containsString("Đề 08"))));
            onView(withId(R.id.listeningAllowReplay)).check(matches(isChecked()));
            scenario.onActivity(activity -> activity.findViewById(R.id.btnStartListening).performClick());
            await(() -> onView(withId(R.id.tvQuestionNumber))
                    .check(matches(withText(containsString("1/39 · Đề 08")))));
            androidx.test.espresso.Espresso.pressBack();
            onView(withText("Thoát")).perform(click());
            await(() -> onView(withId(R.id.listeningRandom)).check(matches(isDisplayed())));
            onView(withId(R.id.listeningRandom)).perform(click());
            onView(withId(R.id.listeningAllowReplay)).perform(click());
            onView(withId(R.id.listeningCount)).perform(swipeDown());
            onView(withId(R.id.listeningCountLabel)).check(matches(not(withText("13 đoạn · 39 câu"))));
            int[] selected = new int[1];
            scenario.onActivity(activity -> selected[0] = ((android.widget.NumberPicker)
                    activity.findViewById(R.id.listeningCount)).getValue());
            scenario.recreate();
            onView(withId(R.id.listeningAllowReplay)).check(matches(not(isChecked())));
            screenshot("02-ngau-nhien");
            scenario.onActivity(activity -> activity.findViewById(R.id.btnStartListening).performClick());
            await(() -> onView(withId(R.id.tvQuestionNumber))
                    .check(matches(withText(containsString("1/" + 3 * selected[0] + " ·")))));
            onView(withId(R.id.btnReplay)).check(matches(not(isDisplayed())));
            androidx.test.espresso.Espresso.pressBack();
            onView(withText("Thoát")).perform(click());
        }
    }

    @Test public void homeReadingAndMockEntryPoints() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("localAuth")));
        Tasks.await(FirebaseAuth.getInstance().signInAnonymously(), 15, TimeUnit.SECONDS);
        try (ActivityScenario<MainActivity> home = ActivityScenario.launch(MainActivity.class)) {
            onView(withText("Listening YBM")).check(matches(isDisplayed()));
            screenshot("20-home-listening-ybm");
            home.onActivity(activity -> activity.findViewById(R.id.cardListening).performClick());
            await(() -> onView(withId(R.id.listeningByPart)).check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            onView(withId(R.id.listeningByPart)).perform(scrollTo(), click());
            await(() -> onView(withId(R.id.itemPart4)).check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            onView(withId(R.id.itemPart4)).perform(scrollTo(), click());
            await(() -> onView(withId(R.id.btnStartListening)).check(matches(isEnabled())));
            onView(withId(R.id.listeningCountLabel)).check(matches(withText("10 đoạn · 30 câu")));
            screenshot("11-part-4-cau-hinh");
            androidx.test.espresso.Espresso.pressBack();
            await(() -> onView(withId(R.id.itemPart4)).check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            androidx.test.espresso.Espresso.pressBack();
            await(() -> onView(withId(R.id.cardReading)).check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            home.onActivity(activity -> activity.findViewById(R.id.cardReading).performClick());
            await(() -> onView(withId(R.id.itemPart5)).check(matches(isDisplayed())));
            screenshot("12-reading");
            androidx.test.espresso.Espresso.pressBack();
            await(() -> onView(withId(R.id.btnStartMockTest)).check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            home.onActivity(activity -> activity.findViewById(R.id.btnStartMockTest).performClick());
            await(() -> onView(withId(R.id.itemTest1)).check(matches(isDisplayed())));
            onView(withId(R.id.itemTest1)).perform(scrollTo(), click());
            await(() -> onView(withId(R.id.tvListeningTimer)).check(matches(isDisplayed())));
            screenshot("13-mock-home");
        } finally {
            FirebaseAuth.getInstance().signOut();
        }
        try (ActivityScenario<ListeningMock> mock = ActivityScenario.launch(new Intent(context(), ListeningMock.class)
                .putExtra(ListeningMock.EXTRA_FULL_DRAFT, true))) {
            assertEquals(54, ListeningMockDefinition.readFullDraft(context()).size());
            onView(withId(R.id.mockStart)).perform(click());
            await(() -> onView(withId(R.id.mockStatus))
                    .check(matches(withText(containsString("thiếu câu hỏi")))));
            screenshot("14-mock-t02-thieu-du-lieu");
        }
    }

    @Test public void countdownSwipeRotationSubmitFiltersReviewAndRetry() throws Exception {
        Context context = context();
        SharedPreferences stats = context.getSharedPreferences("ListeningStats", Context.MODE_PRIVATE);
        int totalBefore = stats.getInt("total_questions", 0);
        int correctBefore = stats.getInt("total_correct", 0);
        Intent learn = practice(context, 3, 2, false);
        try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(learn)) {
            onView(withId(R.id.btnListenNow)).check(matches(isDisplayed()));
            screenshot("03-doc-truoc");
            onView(withId(R.id.optionA)).perform(scrollTo(), click());
            onView(withId(R.id.tvListeningQuestion)).perform(scrollTo(), swipeLeft());
            onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 2/6"))));
            onView(withId(R.id.btnListenNow)).check(matches(isDisplayed()));
            onView(withId(R.id.optionB)).perform(scrollTo(), click());
            rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            onView(withId(R.id.rbB)).check(matches(isChecked()));
            rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            scenario.onActivity(activity -> activity.findViewById(R.id.btnListenNow).performClick());
            onView(withId(R.id.btnListenNow)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            for (int i = 0; i < 4; i++) {
                scenario.onActivity(activity -> activity.findViewById(R.id.btnListeningNext).performClick());
                onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu " + (i + 3) + "/6"))));
                if (i == 0) {
                    onView(withId(R.id.btnListeningNext)).check(matches(withText("Đoạn tiếp")));
                    screenshot("fix-doan-tiep");
                }
                if (i == 1) {
                    onView(withId(R.id.btnListeningPrevious)).check(matches(withText("Đoạn trước")));
                    screenshot("fix-doan-truoc");
                }
                if (i > 0) {
                    onView(withId(R.id.optionA)).perform(scrollTo(), click());
                    onView(withId(R.id.rbA)).check(matches(isChecked()));
                }
            }
            onView(withId(R.id.btnListeningNext)).check(matches(withText("Nộp bài"))).perform(click());
            onView(withText(containsString("Đã làm: 5 câu"))).check(matches(withText(containsString("Trống: 1 câu"))));
            screenshot("04-xac-nhan");
            onView(withText("Tiếp tục làm")).perform(click());
            onView(withId(R.id.rbA)).check(matches(isChecked()));
            onView(withId(R.id.btnListeningNext)).perform(click());
            onView(withText("Nộp bài")).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click());
        }
        onView(withId(R.id.listeningResultDetails)).check(matches(withText("Đúng 4    Sai 1    Trống 1")));
        selectResultFilter(R.id.filterListeningCorrect);
        onView(withContentDescription("Câu 1 · Đúng")).check(matches(isDisplayed()));
        selectResultFilter(R.id.filterListeningBlank);
        onView(withContentDescription("Câu 3 · Trống")).check(matches(isDisplayed()));
        selectResultFilter(R.id.filterListeningAll);
        onView(withContentDescription("Câu 2 · Sai")).check(matches(isDisplayed()));
        selectResultFilter(R.id.filterListeningWrong);
        rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        onView(withId(R.id.filterListeningWrong)).check(matches(isSelected()));
        screenshot("05-ket-qua-loc");
        onView(withContentDescription("Câu 2 · Sai")).perform(scrollTo(), click());
        onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 2/6"))));
        onView(withId(R.id.tvListeningExplanation)).perform(scrollTo())
                .check(matches(withText(containsString("Bạn chọn: B"))));
        onView(withId(R.id.btnTranscript)).perform(scrollTo(), click());
        onView(withId(R.id.tvTranscript)).check(matches(withText(containsString("Nguồn: Fixture AVD"))));
        onView(withId(R.id.btnTranslation)).perform(scrollTo(), click());
        onView(withId(R.id.tvTranslation)).check(matches(withText("Bản dịch fixture.")));
        rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        onView(withId(R.id.tvTranslation)).check(matches(withText("Bản dịch fixture.")));
        rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        screenshot("06-chua-bai");
        androidx.test.espresso.Espresso.pressBack();
        await(() -> onView(withContentDescription("Câu 2 · Sai")).check(matches(isDisplayed())));
        onView(withId(R.id.retryListeningMistakes)).perform(scrollTo(), click());
        await(() -> onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("1/3")))));
        onView(withId(R.id.rbB)).check(matches(not(isChecked())));
        screenshot("07-luyen-lai");
        assertEquals(totalBefore + 6, stats.getInt("total_questions", 0));
        assertEquals(correctBefore + 4, stats.getInt("total_correct", 0));
        onView(withId(R.id.btnBack)).perform(click());
        onView(withText("Thoát")).perform(click());
    }

    @Test public void p1ZoomAndP2Options() throws Exception {
        Context context = context();
        String photo = InstrumentationRegistry.getArguments().getString("testPhoto");
        if (photo != null) {
            try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(practice(context, 1, 1, true))) {
                scenario.onActivity(activity -> {
                    ListeningAttempt attempt = (ListeningAttempt) get(ListeningLearn.class, activity, "attempt");
                    attempt.unitAt(0).imageUrl = android.net.Uri.fromFile(new File(photo)).toString();
                    invoke(activity, "displayImage", new Class<?>[0]);
                });
                await(() -> onView(withId(R.id.imgListening)).check(matches(isClickable())));
                onView(withId(R.id.imgListening)).perform(click());
                onView(withContentDescription("Ảnh câu hỏi")).check(matches(isDisplayed()));
                onView(withContentDescription("Ảnh câu hỏi")).check((view, error) -> {
                    if (error != null) throw error;
                    assertTrue(((android.widget.ImageView) view).getDrawable().getIntrinsicWidth() > 100);
                });
                screenshot("08-phong-to-anh");
                onView(withText("Đóng")).perform(click());
                onView(withId(R.id.optionD)).perform(scrollTo()).check(matches(isDisplayed()));
            }
        }
        try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(practice(context, 2, 1, true))) {
            onView(withId(R.id.optionC)).perform(scrollTo()).check(matches(isDisplayed()));
            onView(withId(R.id.optionD)).check(matches(not(isDisplayed())));
            onView(withId(R.id.btnReplay)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            await(28000, () -> onView(withId(R.id.btnRetryAudio))
                    .check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            screenshot("09-thu-lai-audio");
            String clip = InstrumentationRegistry.getArguments().getString("testSound");
            if (clip != null) {
                scenario.onActivity(activity -> replaceAudio(activity, clip));
                onView(withId(R.id.btnRetryAudio)).perform(scrollTo(), click());
                await(() -> onView(withId(R.id.btnPlayAudio))
                        .check(matches(withContentDescription("Tạm dừng"))));
                onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 1/1"))));
                screenshot("19-audio-sau-thu-lai");
            }
        }
    }

    @Test public void realMediaPlayerAutoplayPauseReplayAndLockWithLocalMedia() throws Exception {
        String clip = InstrumentationRegistry.getArguments().getString(
                "testSound");
        org.junit.Assume.assumeNotNull(clip);
        assertTrue("AVD media fixture missing: " + clip, new File(clip).canRead());
        for (boolean allow : new boolean[]{true, false}) {
            try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(practice(context(), 2, 2, allow))) {
                scenario.onActivity(activity -> redirectAudio(activity, clip));
                await(() -> onView(withId(R.id.btnPlayAudio)).check(matches(withContentDescription("Tạm dừng"))));
                onView(withId(R.id.optionB)).perform(scrollTo(), click());
                onView(withId(R.id.btnPlayAudio)).perform(scrollTo(), click());
                onView(withId(R.id.btnPlayAudio)).check(matches(withContentDescription("Phát audio")));
                onView(withId(R.id.seekAudio)).check(matches(allow ? isEnabled() : not(isEnabled())));
                if (allow) onView(withId(R.id.btnReplay)).perform(scrollTo(), click());
                else onView(withId(R.id.btnPlayAudio)).perform(scrollTo(), click());
                await(12000, () -> onView(withId(R.id.tvAudioStatus))
                        .check(matches(withText(containsString("Đã nghe hết")))));
                onView(withId(R.id.rbB)).check(matches(isChecked()));
                if (!allow) {
                    onView(withId(R.id.btnPlayAudio)).check(matches(not(isEnabled())));
                    onView(withId(R.id.btnListeningNext)).perform(click());
                    onView(withId(R.id.btnListeningPrevious)).perform(click());
                    scenario.recreate();
                    onView(withId(R.id.btnPlayAudio)).check(matches(not(isEnabled())));
                    onView(withId(R.id.rbB)).check(matches(isChecked()));
                    screenshot("10-khoa-nghe-lai");
                }
            }
        }
    }

    @Test public void partFourCountdownSharesOnePlayerAndRestoresPosition() throws Exception {
        String clip = InstrumentationRegistry.getArguments().getString("testSound");
        org.junit.Assume.assumeNotNull(clip);
        try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(practice(context(), 4, 2, false))) {
            scenario.onActivity(activity -> redirectAudio(activity, clip));
            onView(withId(R.id.btnListenNow)).check(matches(isDisplayed()));
            onView(withId(R.id.btnPlayAudio)).check(matches(not(isEnabled())));
            screenshot("15-part-4-doc-truoc");
            await(14000, () -> onView(withId(R.id.btnPlayAudio))
                    .check(matches(withContentDescription("Tạm dừng"))));
            screenshot("16-part-4-tu-phat");
            int position = readPosition(scenario);
            onView(withId(R.id.tvListeningQuestion)).perform(scrollTo(), swipeLeft());
            onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 2/6"))));
            assertTrue(readPosition(scenario) > position);
            onView(withId(R.id.btnPlayAudio)).perform(scrollTo(), click());
            int paused = readPosition(scenario);
            onView(withId(R.id.btnListeningNext)).perform(click());
            onView(withId(R.id.btnListeningNext)).check(matches(withText("Đoạn tiếp"))).perform(click());
            onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 4/6"))));
            onView(withId(R.id.btnListeningPrevious)).check(matches(withText("Đoạn trước"))).perform(click());
            await(() -> onView(withId(R.id.btnPlayAudio)).check(matches(isEnabled())));
            assertEquals(paused, readPosition(scenario), 100);
            onView(withId(R.id.btnPlayAudio)).check(matches(withContentDescription("Phát audio")));
            onView(withId(R.id.seekAudio)).check(matches(not(isEnabled())));
            screenshot("17-part-4-khoi-phuc-vi-tri");
            android.util.Log.i("ListeningYbmQA", "P4 playback persisted after swipe and return, paused at " + paused + " ms");
        }
    }

    @Test public void reviewPlaybackIsManualAndSupportsSpeedAndSeek() throws Exception {
        String clip = InstrumentationRegistry.getArguments().getString("testSound");
        org.junit.Assume.assumeNotNull(clip);
        Intent review = practice(context(), 2, 1, false).putExtra("review", true);
        try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(review)) {
            scenario.onActivity(activity -> redirectAudio(activity, clip));
            await(() -> onView(withId(R.id.seekAudio)).check(matches(isEnabled())));
            onView(withId(R.id.btnPlayAudio)).check(matches(withContentDescription("Phát audio")));
            onView(withId(R.id.btnSpeed)).perform(scrollTo(), click());
            onView(withText("1.25×")).perform(click());
            assertEquals(0, readPosition(scenario));
            onView(withId(R.id.btnPlayAudio)).perform(scrollTo(), click());
            onView(withId(R.id.btnPlayAudio)).check(matches(withContentDescription("Tạm dừng")));
            onView(withId(R.id.seekAudio)).perform(scrollTo(), click());
            await(() -> assertTrue(readPosition(scenario) > 3000));
            screenshot("18-chua-bai-audio");
        }
    }

    @Test public void existingAccountDedupRotationOfflineAndSwitch() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("localAuth")));
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        String email = "listening-a-" + System.nanoTime() + "@example.test";
        String password = "emulator-test-password";
        auth.signOut();
        try {
            Tasks.await(auth.createUserWithEmailAndPassword(email, password), 15, TimeUnit.SECONDS);
            String uid = auth.getCurrentUser().getUid();
            DocumentReference first = db.collection("users").document(uid);
            Map<String, Object> old = new HashMap<>();
            old.put("listening_total_questions", 100L);
            old.put("listening_correct_questions", 80L);
            old.put("displayName", "Old emulator user");
            Tasks.await(first.set(old), 15, TimeUnit.SECONDS);
            auth.signOut();
            Tasks.await(auth.signInWithEmailAndPassword(email, password), 15, TimeUnit.SECONDS);
            try (ActivityScenario<ListeningList> list = ActivityScenario.launch(ListeningList.class)) {
                await(() -> onView(withId(R.id.tvTotalQuestions)).check(matches(withText("80/100"))));
                screenshot("fix-tai-khoan-cu");
            }
            try (ActivityScenario<ListeningLearn> learn = ActivityScenario.launch(practice(context(), 2, 1, true))) {
                onView(withId(R.id.optionA)).perform(scrollTo(), click());
                onView(withId(R.id.btnListeningNext)).perform(click());
                onView(withText("Nộp bài")).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click());
            }
            await(() -> onView(withId(R.id.listeningResultScore)).check(matches(withText(containsString("1/1")))));
            rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            assertServerCounters(first, 81, 101);
            androidx.test.espresso.Espresso.pressBackUnconditionally();

            try (ActivityScenario<ListeningList> list = ActivityScenario.launch(ListeningList.class)) {
                await(() -> onView(withId(R.id.tvTotalQuestions)).check(matches(withText("81/101"))));
                screenshot("fix-da-dong-bo");
                Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS);
                String a = "attempt-A", b = "attempt-B";
                list.onActivity(activity -> {
                    ListeningStats stats = ListeningStats.get(activity);
                    assertTrue(stats.record(a, 1, 1));
                    assertTrue(stats.record(a, 1, 1));
                    assertTrue(stats.record(b, 1, 1));
                    assertTrue(stats.record(a, 1, 1));
                });
                await(() -> onView(withId(R.id.tvTotalQuestions)).check(matches(withText("83/103"))));
                list.recreate();
                onView(withId(R.id.tvTotalQuestions)).check(matches(withText("83/103")));
                screenshot("fix-thong-ke-offline");
                auth.signOut();
                Tasks.await(auth.createUserWithEmailAndPassword("listening-b-" + System.nanoTime()
                        + "@example.test", password), 15, TimeUnit.SECONDS);
                DocumentReference second = db.collection("users").document(auth.getCurrentUser().getUid());
                await(() -> onView(withId(R.id.tvTotalQuestions)).check(matches(withText("0/0"))));
                screenshot("fix-doi-tai-khoan");
                Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS);
                list.onActivity(activity -> assertTrue(ListeningStats.get(activity).record(a, 0, 1)));
                assertServerCounters(second, 0, 1);
                try {
                    Tasks.await(first.get(Source.SERVER), 15, TimeUnit.SECONDS);
                    fail("Second account could read the first account's counters");
                } catch (java.util.concurrent.ExecutionException denied) {
                    assertTrue(denied.getCause() instanceof com.google.firebase.firestore.FirebaseFirestoreException);
                    assertEquals(com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED,
                            ((com.google.firebase.firestore.FirebaseFirestoreException) denied.getCause()).getCode());
                }
                auth.signOut();
                Tasks.await(auth.signInWithEmailAndPassword(email, password), 15, TimeUnit.SECONDS);
                assertServerCounters(first, 83, 103);
                list.onActivity(activity -> assertTrue(ListeningStats.get(activity).record(a, 1, 1)));
                onView(withId(R.id.tvTotalQuestions)).check(matches(withText("83/103")));
                assertServerCounters(first, 83, 103);
                assertEquals("Old emulator user", Tasks.await(first.get(Source.SERVER),
                        15, TimeUnit.SECONDS).getString("displayName"));
                android.util.Log.i("ListeningYbmQA", "UID A: 80/100 → 81/101 after submit and rotations"
                        + " → 83/103 after offline A–A–B–A; UID B isolated at 0/1");
            }
        } finally {
            Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS);
            auth.signOut();
        }
    }

    private static void assertServerCounters(DocumentReference doc, long correct, long total) throws Exception {
        long deadline = SystemClock.elapsedRealtime() + 25_000;
        DocumentSnapshot snapshot;
        do {
            snapshot = Tasks.await(doc.get(Source.SERVER), 8, TimeUnit.SECONDS);
            if (Long.valueOf(correct).equals(snapshot.getLong("listening_correct_questions"))
                    && Long.valueOf(total).equals(snapshot.getLong("listening_total_questions"))) return;
            SystemClock.sleep(150);
        } while (SystemClock.elapsedRealtime() < deadline);
        assertEquals(Long.valueOf(total), snapshot.getLong("listening_total_questions"));
        assertEquals(Long.valueOf(correct), snapshot.getLong("listening_correct_questions"));
    }

    @Test public void partOneWaitsForImageRetriesAndIgnoresPreviousRequest() throws Exception {
        String base = InstrumentationRegistry.getArguments().getString("photoEndpoint");
        String clip = InstrumentationRegistry.getArguments().getString("testSound");
        org.junit.Assume.assumeNotNull(base, clip);
        String request = "?run=" + System.nanoTime();
        try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(practice(context(), 1, 1, false))) {
            scenario.onActivity(activity -> {
                redirectAudio(activity, clip);
                ListeningAttempt attempt = (ListeningAttempt) get(ListeningLearn.class, activity, "attempt");
                attempt.unitAt(0).imageUrl = base + "/late.jpg" + request;
                invoke(activity, "displayImage", new Class<?>[0]);
            });
            await(() -> scenario.onActivity(activity -> assertEquals(Boolean.TRUE,
                    get(ListeningLearn.class, activity, "ready"))));
            onView(withId(R.id.btnPlayAudio)).check(matches(not(isEnabled())));
            assertEquals(0, readPosition(scenario));
            screenshot("fix-p1-cho-anh");
            await(10_000, () -> onView(withId(R.id.imgListening)).check(matches(isClickable())));
            await(() -> assertTrue(readPosition(scenario) > 350));
            screenshot("fix-p1-tu-phat-sau-anh-cham");
        }
        try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(practice(context(), 1, 2, false))) {
            scenario.onActivity(activity -> {
                redirectAudio(activity, clip);
                ListeningAttempt attempt = (ListeningAttempt) get(ListeningLearn.class, activity, "attempt");
                attempt.unitAt(0).imageUrl = base + "/late.jpg" + request + "-old";
                attempt.unitAt(1).imageUrl = base + "/retry.jpg" + request;
                invoke(activity, "displayImage", new Class<?>[0]);
            });
            await(() -> scenario.onActivity(activity -> assertEquals(Boolean.TRUE,
                    get(ListeningLearn.class, activity, "ready"))));
            onView(withId(R.id.btnPlayAudio)).check(matches(not(isEnabled())));
            assertEquals(0, readPosition(scenario));
            onView(withId(R.id.btnListeningNext)).perform(click());
            await(() -> onView(withId(R.id.btnRetryImage)).check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            screenshot("fix-p1-loi-anh");
            SystemClock.sleep(6_000);
            assertEquals(0, readPosition(scenario));
            onView(withId(R.id.btnPlayAudio)).check(matches(not(isEnabled())));
            onView(withId(R.id.btnRetryImage)).perform(scrollTo(), click());
            await(() -> onView(withId(R.id.imgListening)).check(matches(isClickable())));
            await(() -> assertTrue(readPosition(scenario) > 350));
            onView(withId(R.id.btnRetryImage)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            screenshot("fix-p1-phat-sau-khi-thu-lai");
            android.util.Log.i("ListeningYbmQA", "Part 1 held at 0 ms while loading/failed and across stale image;"
                    + " audio advanced after successful retry with replay disabled");
        }
    }

    @Test public void localReviewFallbackUsesVerifiedGroupAndPrefersFirestoreFields() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("reviewedSnapshot")));
        ListeningRepository repository = new ListeningRepository();
        ListeningRepository.Catalog catalog = readCatalog(repository, 2);
        ListeningAttempt attempt = readAttempt(callback -> repository.loadTest(catalog, 8, callback));
        int index = 6; // Original question 13.
        ListeningSession unit = attempt.unitAt(index);
        assertNotNull(ListeningTranslations.lookup(context(), unit));
        String original = unit.audioText;
        unit.audioText += " Modified";
        assertNull(ListeningTranslations.lookup(context(), unit));
        unit.audioText = original;
        ListeningSubQuestion question = unit.questions.get(0);
        question.questionNumber++;
        assertNull(ListeningTranslations.lookup(context(), unit));
        question.questionNumber--;
        String id = unit.documentId;
        unit.documentId = "t18_014";
        assertNull(ListeningTranslations.lookup(context(), unit));
        unit.documentId = id;
        Intent intent = new Intent(context(), ListeningLearn.class)
                .putExtra(ListeningAttempt.EXTRA_ID, attempt.save(context()))
                .putExtra("review", true).putExtra("index", index);
        try (ActivityScenario<ListeningLearn> scenario = ActivityScenario.launch(intent)) {
            onView(withId(R.id.btnTranscript)).perform(scrollTo(), click());
            onView(withId(R.id.tvTranscript)).check(matches(withText(containsString("Phục dựng từ MP3 gốc"))));
            onView(withId(R.id.btnTranslation)).perform(scrollTo(), click());
            onView(withId(R.id.tvTranslation)).check(matches(withText(
                    ListeningTranslations.lookup(context(), unit).getString("vi"))));
            screenshot("fix-chua-bai-ban-viet");
            onView(withId(R.id.tvTranslation)).perform(scrollTo()).check(matches(isDisplayed()));
            screenshot("fix-ban-viet-noi-dung");
            scenario.onActivity(activity -> {
                ListeningAttempt snapshot = (ListeningAttempt) get(ListeningLearn.class, activity, "attempt");
                snapshot.unitAt(index).transcriptVietnamese = "Bản Việt từ Firestore";
                snapshot.unitAt(index).transcriptSource = "Nguồn từ Firestore";
                invoke(activity, "displayQuestion", new Class<?>[0]);
            });
            onView(withId(R.id.tvTranscript)).check(matches(withText(containsString("Nguồn từ Firestore"))));
            onView(withId(R.id.tvTranslation)).check(matches(withText("Bản Việt từ Firestore")));
        }
    }

    @Test public void b4RepositoryBuildsAllElevenCombinationsFromYbm() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("seededCatalog")));
        signIntoB4Catalog();
        ListeningRepository repository = new ListeningRepository();
        int combinations = 0;
        for (int mask = 0; mask < 16; mask++) {
            if (Integer.bitCount(mask) < 2) continue;
            int[] counts = new int[5];
            int questions = 0;
            int units = 0;
            for (int part = 1; part <= 4; part++) {
                if ((mask & (1 << (part - 1))) == 0) continue;
                counts[part] = ListeningAttempt.unitLimit(part);
                questions += counts[part] * (part <= 2 ? 1 : 3);
                units += counts[part];
            }
            final int seed = mask;
            ListeningAttempt attempt = readAttempt(callback -> repository.loadMulti(counts, new Random(seed), callback));
            assertEquals(questions, attempt.questionCount());
            assertEquals(units, attempt.unitCount());
            assertTrue(attempt.multiPart());
            HashSet<String> docs = new HashSet<>();
            HashSet<String> media = new HashSet<>();
            HashSet<Integer> tests = new HashSet<>();
            int[] actualCounts = new int[5];
            int previousPart = 0;
            int index = 0;
            for (int i = 0; i < units; i++) {
                ListeningSession unit = attempt.unit(i);
                assertTrue(unit.part >= previousPart);
                previousPart = unit.part;
                actualCounts[unit.part]++;
                assertTrue(docs.add(unit.part + "/" + unit.documentId));
                assertTrue(media.add(ListeningAttempt.audioPath(unit.audioUrl)));
                assertTrue(unit.ybmNumber >= 1 && unit.ybmNumber <= 10);
                tests.add(unit.ybmNumber);
                for (int q = 0; q < unit.questions.size(); q++) {
                    assertSame(unit, attempt.unitAt(index));
                    assertSame(unit.questions.get(q), attempt.questionAt(index++));
                    assertEquals(unit.questions.get(0).questionNumber + q, unit.questions.get(q).questionNumber);
                }
            }
            assertArrayEquals(counts, actualCounts);
            assertTrue(tests.size() > 1);
            if (mask == 15) {
                assertEquals(100, questions);
                assertEquals(54, media.size());
            }
            combinations++;
            android.util.Log.i("ListeningYbmQA", "B4 combo " + mask + ": " + questions
                    + " questions, " + units + " distinct audio, " + tests.size() + " YBM tests");
        }
        assertEquals(11, combinations);
    }

    @Test public void b4ConfigurationRotationLimitsAndCatalogRetry() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("seededCatalog")));
        signIntoB4Catalog();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        try (ActivityScenario<ListeningList> list = ActivityScenario.launch(ListeningList.class)) {
            onView(withId(R.id.listeningByPart)).check(matches(withText(containsString("Luyện từng Part"))));
            screenshot("b41-loi-vao");
            onView(withId(R.id.itemPart1)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withId(R.id.listeningByPart)).perform(scrollTo(), click());
            onView(withId(R.id.itemPart1)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withId(R.id.listeningByPart)).perform(scrollTo(), click());
            onView(withId(R.id.itemPart1)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            list.onActivity(activity -> activity.findViewById(R.id.listeningCombined).performClick());
            onView(withId(R.id.listeningMultiTotal)).check(matches(withText("Tổng: 31 câu")));
            onView(withId(R.id.listeningAllowReplay)).check(matches(isChecked()));
            onView(withId(R.id.listeningInfo)).perform(click());
            await(() -> onView(withText(containsString("Mỗi đoạn Part 3"))).check(matches(isDisplayed())));
            screenshot("b41-tro-giup");
            onView(withText("Đóng")).perform(click());
            onView(withTagValue(is("selectedPart1"))).perform(click());
            onView(withId(R.id.btnStartListening)).check(matches(not(isEnabled())));
            onView(withTagValue(is("selectedPart3"))).perform(click());
            onView(withTagValue(is("unitsPart3"))).check(matches(withText("13")));
            onView(withTagValue(is("unitsPart4"))).check(matches(withText("10")));
            onView(withTagValue(is("unitsPart2"))).perform(replaceText("251"), closeSoftKeyboard());
            onView(withId(R.id.btnStartListening)).check(matches(not(isEnabled())));
            onView(withTagValue(is("unitsPart2"))).perform(replaceText("3"), closeSoftKeyboard());
            onView(withTagValue(is("unitsPart3"))).perform(replaceText("2"), closeSoftKeyboard());
            onView(withId(R.id.listeningAllowReplay)).perform(scrollTo(), click());
            onView(withId(R.id.listeningMultiTotal)).check(matches(withText("Tổng: 9 câu")));
            rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            onView(withTagValue(is("unitsPart3"))).check(matches(withText("2")));
            onView(withId(R.id.listeningAllowReplay)).check(matches(not(isChecked())));
            screenshot("b41-cau-hinh-xoay");
            rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            Tasks.await(db.disableNetwork(), 15, TimeUnit.SECONDS);
            onView(withId(R.id.btnStartListening)).perform(scrollTo(), click());
            await(20000, () -> onView(withId(R.id.btnRetryListening))
                    .check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            onView(withId(R.id.listeningMultiTotal)).check(matches(withText("Tổng: 9 câu")));
            screenshot("b42-loi-tai-kho");
            Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS);
            onView(withId(R.id.btnRetryListening)).perform(scrollTo(), click());
            await(25000, () -> onView(withId(R.id.tvQuestionNumber))
                    .check(matches(withText(containsString("Câu 1/9")))));
            onView(withId(R.id.btnReplay)).check(matches(withEffectiveVisibility(Visibility.GONE)));
            onView(withId(R.id.tvPartTitle)).check(matches(withText(containsString("Part 2"))));
            androidx.test.espresso.Espresso.pressBack();
            onView(withText("Thoát")).perform(click());
            onView(withId(R.id.listeningMultiTotal)).check(matches(withText("Tổng: 9 câu")));
            androidx.test.espresso.Espresso.pressBack();
        } finally {
            Tasks.await(db.enableNetwork(), 15, TimeUnit.SECONDS);
        }
    }

    @Test public void b4BreakSurvivesRotationAndMixedResultReviewsCorrectUnit() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("localAuth")));
        FirebaseAuth auth = FirebaseAuth.getInstance();
        auth.signOut();
        Tasks.await(auth.signInAnonymously(), 15, TimeUnit.SECONDS);
        DocumentReference user = FirebaseFirestore.getInstance().collection("users")
                .document(auth.getCurrentUser().getUid());
        Tasks.await(user.set(Collections.singletonMap("displayName", "Fixture B4")), 15, TimeUnit.SECONDS);
        String attemptId = mixedFixture().save(context());
        try (ActivityScenario<ListeningLearn> learn = ActivityScenario.launch(new Intent(context(), ListeningLearn.class)
                .putExtra(ListeningAttempt.EXTRA_ID, attemptId))) {
            onView(withId(R.id.optionA)).perform(scrollTo(), click());
            onView(withId(R.id.btnListeningNext)).check(matches(withText("Part tiếp"))).perform(click());
            onView(withId(R.id.listeningBreakTitle)).check(matches(withText(containsString("Part 3"))));
            onView(withId(R.id.listeningContent)).check(matches(not(isDisplayed())));
            rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            screenshot("b42-nghi-part3-xoay");
            learn.onActivity(activity -> {
                assertEquals(0, get(ListeningLearn.class, activity, "index"));
                assertEquals(0L, get(ListeningLearn.class, activity, "readingDeadline"));
                assertFalse((Boolean) get(ListeningLearn.class, activity, "playing"));
            });
            rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            onView(withId(R.id.btnContinueListeningPart)).perform(click());
            onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 2/7"))));
            onView(withId(R.id.btnListenNow)).check(matches(withEffectiveVisibility(Visibility.VISIBLE)));
            onView(withId(R.id.btnListeningPrevious)).check(matches(withText("Part trước"))).perform(click());
            onView(withId(R.id.rbA)).check(matches(isChecked()));
            onView(withId(R.id.btnListeningNext)).perform(click());
            onView(withId(R.id.btnContinueListeningPart)).perform(click());
            onView(withId(R.id.optionA)).perform(scrollTo(), click());
            onView(withId(R.id.btnListeningNext)).check(matches(withText("Câu tiếp"))).perform(click());
            onView(withId(R.id.optionB)).perform(scrollTo(), click());
            learn.onActivity(activity -> redirectAudio(activity, new File(activity.getFilesDir(),
                    "missing-b4-fixture.wav").getAbsolutePath()));
            onView(withId(R.id.btnListenNow)).perform(scrollTo(), click());
            await(() -> onView(withId(R.id.btnRetryAudio))
                    .check(matches(withEffectiveVisibility(Visibility.VISIBLE))));
            onView(withId(R.id.rbB)).check(matches(isChecked()));
            String clip = InstrumentationRegistry.getArguments().getString("testSound");
            if (clip != null) {
                learn.onActivity(activity -> replaceAudio(activity, clip));
                onView(withId(R.id.btnRetryAudio)).perform(scrollTo(), click());
                await(() -> onView(withId(R.id.btnPlayAudio))
                        .check(matches(withContentDescription("Tạm dừng"))));
            }
            onView(withId(R.id.btnListeningNext)).perform(click());
            onView(withId(R.id.btnListeningNext)).perform(click());
            onView(withId(R.id.listeningBreakTitle)).check(matches(withText(containsString("Part 4"))));
            onView(withId(R.id.btnContinueListeningPart)).perform(click());
            for (int i = 0; i < 3; i++) {
                onView(withId(R.id.optionA)).perform(scrollTo(), click());
                onView(withId(R.id.btnListeningNext)).perform(click());
            }
            onView(withText(containsString("Trống: 1 câu"))).check(matches(isDisplayed()));
            screenshot("b43-xac-nhan-nop");
            onView(withText("Tiếp tục làm")).perform(click());
            onView(withId(R.id.rbA)).check(matches(isChecked()));
            onView(withId(R.id.btnListeningNext)).perform(click());
            onView(withText("Nộp bài")).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click());
        }
        try {
            await(() -> onView(withId(R.id.listeningResultScore)).check(matches(withText(containsString("5/7")))));
            onView(withId(R.id.listeningResultBreakdown)).check(matches(withText(containsString("Part 3 · 1/3    Sai 1    Trống 1"))));
            screenshot("b43-ket-qua-theo-part");
            selectResultFilter(R.id.filterListeningWrong);
            rotate(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            onView(withId(R.id.filterListeningWrong)).check(matches(isSelected()));
            rotate(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            onView(withContentDescription("Câu 3 · Sai")).perform(scrollTo(), click());
            onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 3/7"))));
            onView(withId(R.id.tvListeningExplanation)).check(matches(withText(containsString("Bạn chọn: B"))));
            onView(withId(R.id.btnTranscript)).perform(scrollTo(), click());
            onView(withId(R.id.tvTranscript)).check(matches(withText(containsString("Nguồn: Fixture AVD"))));
            onView(withId(R.id.btnTranslation)).perform(scrollTo(), click());
            onView(withId(R.id.tvTranslation)).check(matches(withText("Bản dịch fixture.")));
            screenshot("b43-chua-cau-3");
            androidx.test.espresso.Espresso.pressBack();
            selectResultFilter(R.id.filterListeningBlank);
            onView(withContentDescription("Câu 4 · Trống")).check(matches(isDisplayed()));
            assertServerCounters(user, 5, 7);
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                    assertTrue(ListeningStats.get(context()).record(attemptId, 5, 7)));
            onView(withId(R.id.retryListeningMistakes)).perform(scrollTo(), click());
            await(() -> onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 1/3")))));
            onView(withId(R.id.tvPartTitle)).check(matches(withText(containsString("Part 3"))));
            onView(withId(R.id.rbA)).check(matches(not(isChecked())));
            screenshot("b43-luyen-lai-mot-cum");
            assertServerCounters(user, 5, 7);
            androidx.test.espresso.Espresso.pressBack();
            onView(withText("Thoát")).perform(click());
        } finally {
            auth.signOut();
        }
    }

    @Test public void b4FullEntryTraversesAllHundredAndRetryAllStartsFresh() throws Exception {
        org.junit.Assume.assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("seededCatalog")));
        signIntoB4Catalog();
        try (ActivityScenario<ListeningList> list = ActivityScenario.launch(ListeningList.class)) {
            list.onActivity(activity -> activity.findViewById(R.id.listeningFull).performClick());
            onView(withId(R.id.listeningMultiTotal)).check(matches(withText("Tổng: 100 câu")));
            onView(withTagValue(is("unitsPart1"))).check(androidx.test.espresso.assertion.ViewAssertions.doesNotExist());
            onView(withId(R.id.listeningAllowReplay)).check(matches(isChecked()));
            screenshot("b41-toan-bo");
            onView(withId(R.id.btnStartListening)).perform(scrollTo(), click());
            await(30000, () -> onView(withId(R.id.tvQuestionNumber))
                    .check(matches(withText(containsString("Câu 1/100")))));
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                Activity activity = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                        .iterator().next();
                assertTrue(activity instanceof ListeningLearn);
                ListeningAttempt attempt = (ListeningAttempt) get(ListeningLearn.class, activity, "attempt");
                assertEquals(54, attempt.unitCount());
                int rests = 0;
                for (int index = 0; index < 100; index++) {
                    android.widget.TextView number = activity.findViewById(R.id.tvQuestionNumber);
                    assertTrue(number.getText().toString().startsWith("Câu " + (index + 1) + "/100"));
                    if (index == 99) break;
                    activity.findViewById(R.id.btnListeningNext).performClick();
                    if (index == 5 || index == 30 || index == 69) {
                        assertEquals(android.view.View.VISIBLE, activity.findViewById(R.id.listeningPartBreak).getVisibility());
                        assertEquals(index, get(ListeningLearn.class, activity, "index"));
                        activity.findViewById(R.id.btnContinueListeningPart).performClick();
                        rests++;
                    }
                }
                assertEquals(3, rests);
            });
            screenshot("b42-cau-100");
            onView(withId(R.id.btnListeningNext)).perform(click());
            onView(withText(containsString("Trống: 100 câu"))).check(matches(isDisplayed()));
            onView(withText("Nộp bài")).inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog()).perform(click());
            await(() -> onView(withId(R.id.listeningResultScore)).check(matches(withText(containsString("0/100")))));
            onView(withId(R.id.listeningResultBreakdown)).check(matches(withText(containsString("Part 4 · 0/30"))));
            screenshot("b43-ket-qua-100");
            onView(withId(R.id.retryListeningAll)).perform(scrollTo(), click());
            await(() -> onView(withId(R.id.tvQuestionNumber)).check(matches(withText(containsString("Câu 1/100")))));
            androidx.test.espresso.Espresso.pressBack();
            onView(withText("Thoát")).perform(click());
            androidx.test.espresso.Espresso.pressBack();
        }
    }

    private static void signIntoB4Catalog() throws Exception {
        if (!"true".equals(InstrumentationRegistry.getArguments().getString("localAuth"))) return;
        FirebaseAuth auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() == null) Tasks.await(auth.signInAnonymously(), 15, TimeUnit.SECONDS);
        Tasks.await(auth.getCurrentUser().getIdToken(false), 15, TimeUnit.SECONDS);
    }

    private static ListeningAttempt mixedFixture() {
        ArrayList<ListeningSession> units = new ArrayList<>();
        for (int part = 2; part <= 4; part++) {
            int first = firstQuestion(part, 0);
            ListeningSession unit = unit(row(part, 1, first), first);
            unit.audioUrl += "/" + part;
            units.add(unit);
        }
        return new ListeningAttempt(0, units);
    }

    private static int readPosition(ActivityScenario<ListeningLearn> scenario) {
        int[] milliseconds = new int[1];
        scenario.onActivity(activity -> milliseconds[0] =
                ((ListeningAudioPlayer) get(ListeningLearn.class, activity, "audio")).position());
        return milliseconds[0];
    }

    private static void selectResultFilter(int id) {
        await(() -> {
            onView(withId(id)).perform(scrollTo(), click());
            onView(withId(id)).check(matches(isSelected()));
        });
    }

    private static void redirectAudio(ListeningLearn activity, String clip) {
        replaceAudio(activity, clip);
        invoke(activity, "prepareAudio", new Class<?>[0]);
    }

    private static void replaceAudio(ListeningLearn activity, String clip) {
        ListeningAudioPlayer original = (ListeningAudioPlayer) get(ListeningLearn.class, activity, "audio");
        original.release();
        ListeningAudioPlayer.Listener listener = (ListeningAudioPlayer.Listener)
                get(ListeningAudioPlayer.class, original, "listener");
        set(activity, "audio", new ListeningAudioPlayer(activity, listener) {
            @Override public void prepare(String url, int position, float speed, boolean waitForSeek) {
                super.prepare(clip, position, speed, waitForSeek);
            }
        });
    }

    private static ListeningRepository.Catalog readCatalog(ListeningRepository repository, int part) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ListeningRepository.Catalog> value = new AtomicReference<>();
        AtomicReference<String> error = new AtomicReference<>();
        repository.loadCatalog(part, new ListeningRepository.CatalogCallback() {
            public void loaded(ListeningRepository.Catalog catalog) { value.set(catalog); latch.countDown(); }
            public void failed(String reason) { error.set(reason); latch.countDown(); }
            public void timedOut(String reason) { failed(reason); }
        });
        assertTrue(latch.await(25, TimeUnit.SECONDS));
        assertNull(error.get(), error.get());
        return value.get();
    }

    private static ListeningAttempt readAttempt(Consumer<ListeningRepository.AttemptCallback> start) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<ListeningAttempt> value = new AtomicReference<>();
        AtomicReference<String> error = new AtomicReference<>();
        start.accept(new ListeningRepository.AttemptCallback() {
            public void loaded(ListeningAttempt attempt) { value.set(attempt); latch.countDown(); }
            public void failed(String reason) { error.set(reason); latch.countDown(); }
        });
        assertTrue(latch.await(25, TimeUnit.SECONDS));
        assertNull(error.get(), error.get());
        return value.get();
    }

    private static Intent practice(Context context, int part, int count, boolean allowReplay) throws Exception {
        ArrayList<ListeningSession> units = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int first = firstQuestion(part, part == 3 ? 0 : i);
            units.add(unit(row(part, part == 3 ? i + 1 : 1, first), first));
        }
        ListeningAttempt attempt = new ListeningAttempt(part, units);
        assertTrue(attempt.isValid());
        return new Intent(context, ListeningLearn.class)
                .putExtra(ListeningAttempt.EXTRA_ID, attempt.save(context))
                .putExtra(ListeningIntro.EXTRA_REPLAY, allowReplay);
    }

    private static int firstQuestion(int part, int index) {
        return new int[]{0, 1, 7, 32, 71}[part] + index * (part <= 2 ? 1 : 3);
    }

    private static ListeningCatalogEntry row(int part, int number, int first) {
        return ListeningCatalogEntry.read(part, String.format(Locale.ROOT, "t%d_%03d", 10 + number, first),
                fields(part, first));
    }

    private static ListeningSession unit(ListeningCatalogEntry entry, int first) {
        if (entry.part <= 2) return entry.resolve(Collections.emptyMap());
        Map<String, Map<String, Object>> data = new HashMap<>();
        for (int i = first; i < first + 3; i++) {
            data.put(String.format(Locale.ROOT, "%03d", i), fields(entry.part, i));
        }
        return entry.resolve(data);
    }

    private static Map<String, Object> fields(int part, int number) {
        Map<String, Object> values = new HashMap<>();
        values.put("part", (long) part);
        values.put("audioUrl", UNREACHABLE_AUDIO);
        values.put("audioText", "Fixture transcript.");
        values.put("transcriptSource", "Fixture AVD");
        values.put("transcriptVietnamese", "Bản dịch fixture.");
        if (part == 1) values.put("imageUrl", "https://127.0.0.1:1/image");
        values.put("questionNumber", (long) number);
        values.put("question", "Câu hỏi kiểm thử " + number + "?");
        values.put("correctAnswer", "A");
        for (char option : "ABCD".toCharArray()) values.put("option" + option, "Lựa chọn " + option);
        return values;
    }

    private static Object get(Class<?> type, Object object, String name) {
        try {
            Field field = type.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(object);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void set(Activity activity, String name, Object value) {
        try {
            Field field = activity.getClass().getDeclaredField(name);
            field.setAccessible(true);
            field.set(activity, value);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void invoke(Activity activity, String name, Class<?>[] types, Object... values) {
        try {
            Method method = activity.getClass().getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(activity, values);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static void await(Runnable check) { await(6_000, check); }

    private static void await(long timeout, Runnable check) {
        long end = SystemClock.elapsedRealtime() + timeout;
        while (true) {
            try {
                check.run();
                return;
            } catch (AssertionError | NoMatchingViewException error) {
                if (SystemClock.elapsedRealtime() >= end) throw error;
                SystemClock.sleep(75);
            }
        }
    }

    private static void rotate(int orientation) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                        .iterator().next().setRequestedOrientation(orientation));
        int expected = orientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                ? android.content.res.Configuration.ORIENTATION_LANDSCAPE
                : android.content.res.Configuration.ORIENTATION_PORTRAIT;
        await(() -> {
            AtomicReference<Activity> current = new AtomicReference<>();
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> current.set(
                    ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED)
                            .stream().findFirst().orElse(null)));
            assertNotNull(current.get());
            assertEquals(expected, current.get().getResources().getConfiguration().orientation);
        });
        InstrumentationRegistry.getInstrumentation().waitForIdleSync();
    }

    private static Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    private static void screenshot(String name) {
        android.app.Instrumentation instrumentation = InstrumentationRegistry.getInstrumentation();
        instrumentation.waitForIdleSync();
        Bitmap bitmap = null;
        for (int attempt = 0; attempt < 5; attempt++) {
            SystemClock.sleep(250);
            Bitmap frame = instrumentation.getUiAutomation().takeScreenshot();
            if (frame == null) continue;
            if (hasVisibleContent(frame)) {
                bitmap = frame;
                break;
            }
            frame.recycle();
        }
        assertNotNull("No visible frame for " + name, bitmap);
        File file = new File(context().getCacheDir(), name + ".png");
        try (FileOutputStream out = new FileOutputStream(file)) {
            assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out));
        } catch (java.io.IOException error) {
            throw new AssertionError(error);
        } finally {
            bitmap.recycle();
        }
    }

    private static boolean hasVisibleContent(Bitmap frame) {
        for (int row = 1; row < 8; row++) {
            for (int column = 1; column < 8; column++) {
                int pixel = frame.getPixel(frame.getWidth() * column / 8, frame.getHeight() * row / 8);
                if ((pixel & 0x00ffffff) != 0) return true;
            }
        }
        return false;
    }
}
