package com.example.finalproject.test;

import android.content.SharedPreferences;

import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ReadingDraftTest {
    private static final String P1 = "mock_tests/test01/part01/q1";
    private static final String P3 = "mock_tests/test01/part03/q32/questions/q32";
    private static final String P5 = "mock_tests/test01/part05/q101";
    private static final String P6 = "mock_tests/test01/part06/Passage_1/questions_part6/q131";

    @Test public void savesAnswersFlagsPositionAndPlayedAudio() {
        FakePrefs prefs = new FakePrefs();
        ReadingDraft draft = new ReadingDraft(prefs);

        draft.choose(3, P3, "B");
        assertEquals("B", draft.localChoices(3).get(P3));
        assertTrue(draft.localChoices(4).isEmpty());

        Map<String, String> remote = new HashMap<>();
        remote.put("mock_tests/test01/part03/q32/questions/q33", "C");
        Map<String, String> merged = draft.mergeChoices(remote, 3);
        assertEquals("C", merged.get("mock_tests/test01/part03/q32/questions/q33"));
        assertEquals("B", merged.get(P3));
        assertEquals(1, remote.size());

        draft.toggleFlag(3, P3, 3);
        assertTrue(draft.isFlagged(3, P3));
        assertEquals("Part 3 · Câu 3", draft.flaggedQuestions());
        draft.toggleFlag(3, P3, 3);
        assertFalse(draft.isFlagged(3, P3));
        assertEquals("", draft.flaggedQuestions());

        draft.rememberPosition(3, 5);
        assertEquals(5, draft.position(3));
        assertEquals(0, draft.position(1));

        draft.markAudioPlayed(3, "q32");
        assertTrue(draft.isAudioPlayed(3, "q32"));
        assertFalse(draft.isAudioPlayed(4, "q32"));
        draft.markAudioPlayed(1, P1);
        assertTrue(draft.isAudioPlayed(1, P1));

        assertTrue(draft.hasListeningData());
        assertEquals(4, prefs.getAll().size()); // 1 đáp án + 1 vị trí + 2 played
    }

    @Test public void clearRemovesAnswersFlagsPositionPlayedAndListeningData() {
        FakePrefs prefs = new FakePrefs();
        ReadingDraft draft = new ReadingDraft(prefs);
        draft.choose(1, P1, "A");
        draft.toggleFlag(1, P1, 1);
        draft.rememberPosition(1, 2);
        draft.markAudioPlayed(1, P1);
        draft.choose(5, P5, "D");
        assertTrue(draft.hasListeningData());
        draft.clear();
        assertTrue(prefs.getAll().isEmpty());
        assertFalse(draft.hasListeningData());
        assertTrue(draft.localChoices(1).isEmpty());
        assertFalse(draft.isFlagged(1, P1));
        assertEquals(0, draft.position(1));
        assertFalse(draft.isAudioPlayed(1, P1));
        assertEquals("", draft.flaggedQuestions());
        assertFalse(new ReadingDraft(prefs).hasListeningData());
    }

    @Test public void readingKeysRemainCompatibleAndDoNotBlockSubmission() {
        FakePrefs prefs = new FakePrefs();
        ReadingDraft draft = new ReadingDraft(prefs);
        draft.choose(5, P5, "A");
        draft.toggleFlag(6, P6, 4);
        draft.rememberPosition(7, 3);
        draft.rememberPosition(1, 2); // chỉ vị trí, không phải dữ liệu làm bài Listening
        assertFalse(draft.hasListeningData());
        assertEquals("A", draft.localChoices(5).get(P5));
        assertFalse(draft.localChoices(5).containsKey("mock_tests/test01/part01/q1"));
        assertTrue(draft.isFlagged(6, P6));
        assertEquals(3, draft.position(7));
        assertEquals("Part 6 · Câu 4", draft.flaggedQuestions());
    }

    @Test public void eachListeningDataTypeTriggersSubmissionGuard() {
        String[] types = {"answer", "flag", "played"};
        for (String type : types) {
            FakePrefs prefs = new FakePrefs();
            ReadingDraft draft = new ReadingDraft(prefs);
            assertFalse(draft.hasListeningData());
            if ("answer".equals(type)) draft.choose(2, "mock_tests/test01/part02/q7", "A");
            if ("flag".equals(type)) draft.toggleFlag(4, "mock_tests/test01/part04/q71/questions/q71", 1);
            if ("played".equals(type)) draft.markAudioPlayed(3, "q32");
            assertTrue("Thiếu chặn loại " + type, draft.hasListeningData());
        }
    }

    @Test public void remoteListeningDataBlocksSubmissionWithoutLocalDraft() {
        assertFalse(ReadingDraft.hasRemoteListeningData(null));
        assertFalse(ReadingDraft.hasRemoteListeningData(new HashMap<>()));
        assertFalse(ReadingDraft.blocksSubmission(false, null));
        assertFalse(ReadingDraft.blocksSubmission(false, new HashMap<>()));

        Map<String, Object> readingOnly = new HashMap<>();
        readingOnly.put("part5", 20L);
        Map<String, Object> readingAnswers = new HashMap<>();
        readingAnswers.put("part5", "mock_tests/test01/part05/q101");
        readingOnly.put("answers", readingAnswers);
        assertFalse(ReadingDraft.hasRemoteListeningData(readingOnly));
        assertFalse(ReadingDraft.blocksSubmission(false, readingOnly));

        for (int part = 1; part <= 4; part++) {
            Map<String, Object> withPart = new HashMap<>();
            withPart.put("part" + part, 1L);
            assertTrue("Thiếu chặn part" + part, ReadingDraft.hasRemoteListeningData(withPart));
            assertTrue(ReadingDraft.blocksSubmission(false, withPart));

            Map<String, Object> partMap = new HashMap<>();
            partMap.put("mock_tests/test01/part0" + part + "/q1", "A");
            Map<String, Object> answers = new HashMap<>();
            answers.put("part" + part, partMap);
            Map<String, Object> withAnswers = new HashMap<>();
            withAnswers.put("answers", answers);
            assertTrue("Thiếu chặn answers.part" + part,
                    ReadingDraft.hasRemoteListeningData(withAnswers));
            assertTrue(ReadingDraft.blocksSubmission(false, withAnswers));

            Map<String, Object> dotted = new HashMap<>();
            dotted.put("answers.part" + part, partMap);
            assertTrue(ReadingDraft.hasRemoteListeningData(dotted));
        }

        Map<String, Object> emptyPartMap = new HashMap<>();
        emptyPartMap.put("part1", new HashMap<>());
        Map<String, Object> emptyAnswers = new HashMap<>();
        emptyAnswers.put("answers", emptyPartMap);
        assertFalse(ReadingDraft.hasRemoteListeningData(emptyAnswers));

        Map<String, Object> nullParts = new HashMap<>();
        nullParts.put("part1", null);
        nullParts.put("part2", null);
        assertFalse(ReadingDraft.hasRemoteListeningData(nullParts));

        assertTrue(ReadingDraft.blocksSubmission(true, null));
        assertTrue(ReadingDraft.blocksSubmission(true, readingOnly));
    }

    /** SharedPreferences giả trong bộ nhớ để test offline không cần Robolectric/Android. */
    private static final class FakePrefs implements SharedPreferences {
        private final Map<String, Object> data = new LinkedHashMap<>();

        @Override public Map<String, ?> getAll() { return new HashMap<>(data); }

        @Override public String getString(String key, String defValue) {
            Object value = data.get(key);
            return value instanceof String ? (String) value : defValue;
        }

        @Override public Set<String> getStringSet(String key, Set<String> defValues) {
            return defValues;
        }

        @Override public int getInt(String key, int defValue) {
            Object value = data.get(key);
            return value instanceof Integer ? (Integer) value : defValue;
        }

        @Override public long getLong(String key, long defValue) {
            Object value = data.get(key);
            return value instanceof Long ? (Long) value : defValue;
        }

        @Override public float getFloat(String key, float defValue) {
            Object value = data.get(key);
            return value instanceof Float ? (Float) value : defValue;
        }

        @Override public boolean getBoolean(String key, boolean defValue) {
            Object value = data.get(key);
            return value instanceof Boolean ? (Boolean) value : defValue;
        }

        @Override public boolean contains(String key) { return data.containsKey(key); }

        @Override public Editor edit() { return new FakeEditor(); }

        @Override public void registerOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {}

        @Override public void unregisterOnSharedPreferenceChangeListener(
                OnSharedPreferenceChangeListener listener) {}

        private final class FakeEditor implements Editor {
            @Override public Editor putString(String key, String value) {
                if (value == null) data.remove(key); else data.put(key, value);
                return this;
            }

            @Override public Editor putStringSet(String key, Set<String> values) {
                if (values == null) data.remove(key);
                else data.put(key, new HashSet<>(values));
                return this;
            }

            @Override public Editor putInt(String key, int value) {
                data.put(key, value);
                return this;
            }

            @Override public Editor putLong(String key, long value) {
                data.put(key, value);
                return this;
            }

            @Override public Editor putFloat(String key, float value) {
                data.put(key, value);
                return this;
            }

            @Override public Editor putBoolean(String key, boolean value) {
                data.put(key, value);
                return this;
            }

            @Override public Editor remove(String key) {
                data.remove(key);
                return this;
            }

            @Override public Editor clear() {
                data.clear();
                return this;
            }

            @Override public boolean commit() { return true; }

            @Override public void apply() {}
        }
    }
}
