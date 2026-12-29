package com.example.finalproject.listening;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import org.junit.Test;

public class ListeningYbmTest {
    @Test public void readsAllFortyPartTestPairsBeforeDuringAndAfterMetadataUpdate() {
        for (int part = 1; part <= 4; part++) {
            for (int number = 1; number <= 10; number++) {
                int question = new int[]{0, 1, 7, 32, 71}[part];
                // Canonical t01-t10 ids and legacy t11-t20 ids name the same test.
                for (String id : new String[]{
                        String.format(Locale.ROOT, "t%02d_%03d", number, question),
                        String.format(Locale.ROOT, "t%02d_%03d", number + 10, question)}) {
                    Map<String, Object> fields = values(part, question);
                    assertEntry(part, number, id, fields, question);
                    for (Object metadata : new Object[]{String.valueOf(number), number + 0.0d,
                            number + 1L, (long) number}) {
                        fields.put("ybmTestNumber", metadata);
                        assertEntry(part, number, id, fields, question);
                    }
                }
            }
        }
    }

    @Test public void catalogDeduplicatesParallelCopiesPreferringCanonicalIds() {
        Map<String, Object> shared = values(1, 1);
        List<ListeningCatalogEntry> input = Arrays.asList(
                ListeningCatalogEntry.read(1, "t11_001", shared),
                ListeningCatalogEntry.read(1, "t01_001", shared),
                ListeningCatalogEntry.read(1, "t12_007", values(1, 7)),
                ListeningCatalogEntry.read(1, "t11_002", values(1, 2)));
        ListeningRepository.Catalog catalog = new ListeningRepository.Catalog(1, input);
        assertEquals(3, catalog.entries.size());
        assertEquals("t01_001", catalog.entries.get(0).documentId);
        assertEquals("t11_002", catalog.entries.get(1).documentId);
        assertEquals("t12_007", catalog.entries.get(2).documentId);
        for (ListeningCatalogEntry entry : catalog.entries) {
            assertNotNull(entry.resolve(Collections.emptyMap()));
        }
    }

    @Test public void legacyIdAloneStillLoadsAndMapsToCanonicalTranslationKey() {
        assertEquals(8, ListeningYbm.number("t18_014", null));
        assertEquals(8, ListeningYbm.number("t08_014", null));
        assertEquals("t08_014", ListeningYbm.canonicalId("t18_014"));
        assertEquals("t08_014", ListeningYbm.canonicalId("t08_014"));
        assertEquals("demo_zenlish", ListeningYbm.canonicalId("demo_zenlish"));
        ListeningCatalogEntry legacy = ListeningCatalogEntry.read(2, "t18_014", values(2, 14));
        assertNotNull(legacy);
        assertNotNull(legacy.resolve(Collections.emptyMap()));
    }

    @Test public void claimAudioAcceptsNullSetAndDeduplicatesByPath() {
        ListeningSession one = multiUnit(1, 1);
        ListeningSession two = multiUnit(1, 2);
        two.audioUrl = one.audioUrl + "?token=other";
        assertTrue(ListeningRepository.claimAudio(null, one));
        HashSet<String> seen = new HashSet<>();
        assertTrue(ListeningRepository.claimAudio(seen, one));
        assertFalse(ListeningRepository.claimAudio(seen, two));
        assertTrue(ListeningRepository.claimAudio(seen, multiUnit(1, 3)));
    }

    @Test public void randomAndRetryUseWholeDistinctUnits() {
        ArrayList<ListeningSession> units = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            int first = 32 + i * 3;
            String id = String.format(Locale.ROOT, "t11_%03d", first);
            units.add(ListeningCatalogEntry.read(3, id, values(3, first)).resolve(children(first)));
        }
        units.addAll(new ArrayList<>(units));
        ListeningAttempt attempt = ListeningAttempt.random(3, units, new Random(42));
        assertTrue(attempt.isValid());
        assertEquals(13, attempt.unitCount());
        assertEquals(39, attempt.questionCount());
        List<String> answers = new ArrayList<>(Collections.nCopies(39, "A"));
        answers.set(1, "B");
        answers.set(2, "");
        assertArrayEquals(new int[]{37, 1, 1}, attempt.score(answers));
        ListeningAttempt retry = attempt.retry(answers, true);
        assertEquals(1, retry.unitCount());
        assertEquals(3, retry.questionCount());
        assertEquals(attempt.unitAt(0).documentId, retry.unitAt(2).documentId);
        assertEquals(13, attempt.retry(answers, false).unitCount());
        assertEquals(0, attempt.retry(Collections.nCopies(39, "A"), true).unitCount());
    }

    @Test public void refusesNonConsecutiveChildrenAndKeepsOptionalTextOptional() {
        ListeningCatalogEntry entry = ListeningCatalogEntry.read(3, "t11_032", values(3, 32));
        Map<String, Map<String, Object>> rows = children(32);
        rows.remove("033");
        rows.put("035", values(3, 35));
        assertNull(entry.resolve(rows));
        ListeningSession valid = entry.resolve(children(32));
        assertNotNull(valid);
        assertEquals("", valid.audioText);
        assertEquals("", valid.transcriptVietnamese);
    }

    @Test public void refusesAFullSizedTestWithTheWrongQuestionRange() {
        List<ListeningCatalogEntry> entries = new ArrayList<>();
        for (int question = 2; question <= 7; question++) {
            String id = String.format(Locale.ROOT, "t11_%03d", question);
            entries.add(ListeningCatalogEntry.read(1, id, values(1, question)));
        }
        List<Integer> failures = new ArrayList<>();
        new ListeningRepository().loadTest(new ListeningRepository.Catalog(1, entries), 1,
                new ListeningRepository.AttemptCallback() {
                    public void loaded(ListeningAttempt attempt) { fail("Unexpected attempt"); }
                    public void failed(int message, int part) { failures.add(message); }
                });
        assertEquals(1, failures.size());
        assertEquals(Integer.valueOf(com.example.finalproject.R.string.listening_incomplete_test), failures.get(0));
    }

    private static ListeningSession multiUnit(int part, int first) {
        Map<String, Object> fields = values(part, first);
        fields.put("audioUrl", "https://example.invalid/audio/" + first);
        return ListeningCatalogEntry.read(part, String.format(Locale.ROOT, "t11_%03d", first), fields)
                .resolve(part <= 2 ? Collections.emptyMap() : children(first));
    }

    private void assertEntry(int part, int number, String id, Map<String, Object> fields, int question) {
        ListeningCatalogEntry entry = ListeningCatalogEntry.read(part, id, fields);
        assertNotNull(entry);
        ListeningSession unit = entry.resolve(part <= 2 ? Collections.emptyMap() : children(question));
        assertNotNull(unit);
        assertEquals(id, unit.documentId);
        assertEquals(fields.get("audioUrl"), unit.audioUrl);
        assertEquals(question, unit.questions.get(0).questionNumber);
        assertEquals(String.format(Locale.ROOT, "Đề %02d", number), unit.ybmLabel());
    }

    private static Map<String, Object> values(int part, int question) {
        Map<String, Object> fields = new HashMap<>();
        fields.put("part", (long) part);
        fields.put("questionNumber", (long) question);
        fields.put("audioUrl", "https://example.invalid/audio");
        if (part == 1) fields.put("imageUrl", "https://example.invalid/image");
        fields.put("correctAnswer", "A");
        fields.put("question", "Fixture?");
        for (char option : "ABCD".toCharArray()) fields.put("option" + option, "Fixture " + option);
        return fields;
    }

    private static Map<String, Map<String, Object>> children(int first) {
        Map<String, Map<String, Object>> rows = new HashMap<>();
        for (int i = first; i < first + 3; i++) {
            rows.put(String.format(Locale.ROOT, "%03d", i), values(3, i));
        }
        return rows;
    }
}
