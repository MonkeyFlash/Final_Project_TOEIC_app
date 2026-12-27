package com.example.finalproject.test;

import org.junit.Test;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/** Kiểm thử offline hoàn toàn từ fixture trích commit-request.json của mock_tests/test01. */
public class ListeningMockDataTest {
    private static final String[] FIELD_KEYS = {
            "audioUrl", "imageUrl", "question", "optionA", "optionB",
            "optionC", "optionD", "correctAnswer"
    };

    @Test public void fixturePassesValidationForAllParts() throws Exception {
        int[] expectedUnits = {6, 25, 13, 10};
        int[] expectedQuestions = {6, 25, 39, 30};
        for (int part = 1; part <= 4; part++) {
            List<ListeningMockData.Unit> units = units(part);
            assertNull("Part " + part + " phải hợp lệ", ListeningMockData.validate(part, units));
            assertEquals(expectedUnits[part - 1], units.size());
            int count = 0;
            for (ListeningMockData.Unit unit : units) count += unit.questions.size();
            assertEquals(expectedQuestions[part - 1], count);
        }
        assertEquals(6, imageCount(units(1)));
        assertEquals(0, imageCount(units(2)));
        assertEquals(3, imageCount(units(3)));
        assertEquals(2, imageCount(units(4)));
    }

    @Test public void sortsQuestionNumbersNumerically() throws Exception {
        List<ListeningMockData.Unit> part1 = new ArrayList<>(units(1));
        Collections.reverse(part1);
        List<ListeningMockData.Unit> sorted1 = ListeningMockData.sortUnits(part1);
        assertIds(sorted1, "q1", "q2", "q3", "q4", "q5", "q6");

        List<ListeningMockData.Unit> part2 = new ArrayList<>(units(2));
        Collections.reverse(part2);
        List<ListeningMockData.Unit> sorted2 = ListeningMockData.sortUnits(part2);
        List<String> expected2 = new ArrayList<>();
        for (int n = 7; n <= 31; n++) expected2.add("q" + n);
        assertIds(sorted2, expected2.toArray(new String[0]));

        List<ListeningMockData.Unit> part3 = units(3);
        int expectedChildren = 32;
        for (ListeningMockData.Unit unit : part3) {
            assertEquals(3, unit.questions.size());
            for (ListeningMockData.Item item : unit.questions) {
                assertEquals(expectedChildren++, item.questionNumber);
            }
        }
        assertEquals(71, part3.get(12).questions.get(2).questionNumber + 1);

        List<ListeningMockData.Unit> part4 = units(4);
        int last = 0;
        for (ListeningMockData.Unit unit : part4) {
            assertEquals(3, unit.questions.size());
            for (ListeningMockData.Item item : unit.questions) last = item.questionNumber;
        }
        assertEquals(100, last);
    }

    @Test public void readsGroupedUnitsAndExpectedImages() throws Exception {
        List<ListeningMockData.Unit> part3 = units(3);
        assertEquals("q32", part3.get(0).id);
        assertEquals("q68", part3.get(12).id);
        List<String> p3Images = new ArrayList<>();
        for (ListeningMockData.Unit unit : part3) {
            if (unit.imageUrl != null && !unit.imageUrl.isEmpty()) p3Images.add(unit.id);
        }
        assertEquals(java.util.Arrays.asList("q62", "q65", "q68"), p3Images);

        List<ListeningMockData.Unit> part4 = units(4);
        assertEquals("q71", part4.get(0).id);
        assertEquals("q98", part4.get(9).id);
        List<String> p4Images = new ArrayList<>();
        for (ListeningMockData.Unit unit : part4) {
            if (unit.imageUrl != null && !unit.imageUrl.isEmpty()) p4Images.add(unit.id);
        }
        assertEquals(java.util.Arrays.asList("q95", "q98"), p4Images);
        assertEquals(3, ListeningMockData.expectedImageCount(3));
        assertEquals(2, ListeningMockData.expectedImageCount(4));
    }

    @Test public void imageIsOptionalForListeningPart3ButRequiredForPart1() throws Exception {
        List<ListeningMockData.Unit> part3 = units(3);
        ListeningMockData.Unit withImage = part3.get(10);
        assertEquals("q62", withImage.id);
        part3.set(10, new ListeningMockData.Unit(withImage.part, withImage.id, withImage.path,
                withImage.declaredPart, withImage.audioUrl, withImage.audioText, null,
                withImage.questions));
        assertNull(ListeningMockData.validate(3, part3));

        List<ListeningMockData.Unit> part1 = units(1);
        ListeningMockData.Unit first = part1.get(0);
        part1.set(0, new ListeningMockData.Unit(first.part, first.id, first.path,
                first.declaredPart, first.audioUrl, first.audioText, null, first.questions));
        String error = ListeningMockData.validate(1, part1);
        assertNotNull(error);
        assertTrue(error.contains("imageUrl"));
    }

    @Test public void rejectsMissingExtraAndWrongPart2Options() throws Exception {
        List<ListeningMockData.Unit> missing = units(2);
        missing.remove(missing.size() - 1);
        assertNotNull(ListeningMockData.validate(2, missing));

        List<ListeningMockData.Unit> extra = new ArrayList<>(units(1));
        extra.add(extra.get(0));
        assertNotNull(ListeningMockData.validate(1, extra));

        Map<String, Map<String, Object>> docs = fixture();
        String q7 = "mock_tests/test01/part02/q7";
        docs.get(q7).put("optionD", "An extra option");
        List<ListeningMockData.Unit> extraOption = build(2, docs);
        String error = ListeningMockData.validate(2, extraOption);
        assertNotNull(error);
        assertTrue(error.contains("A–C"));

        Map<String, Map<String, Object>> missingOptionDocs = fixture();
        missingOptionDocs.get(q7).remove("optionC");
        error = ListeningMockData.validate(2, build(2, missingOptionDocs));
        assertNotNull(error);
        assertTrue(error.contains("A–C"));

        Map<String, Map<String, Object>> noAudioDocs = fixture();
        noAudioDocs.get(q7).remove("audioUrl");
        error = ListeningMockData.validate(2, build(2, noAudioDocs));
        assertNotNull(error);
        assertTrue(error.contains("audioUrl"));

        Map<String, Map<String, Object>> noUnitAudioDocs = fixture();
        noUnitAudioDocs.get("mock_tests/test01/part03/q32").remove("audioUrl");
        error = ListeningMockData.validate(3, build(3, noUnitAudioDocs));
        assertNotNull(error);
        assertTrue(error.contains("audioUrl"));

        Map<String, Map<String, Object>> missingChildDocs = fixture();
        missingChildDocs.remove("mock_tests/test01/part04/q71/questions/q73");
        error = ListeningMockData.validate(4, build(4, missingChildDocs));
        assertNotNull(error);
        assertTrue(error.contains("3 câu hỏi"));

        Map<String, Map<String, Object>> wrongPartDocs = fixture();
        wrongPartDocs.get(q7).put("part", 1L);
        assertNotNull(ListeningMockData.validate(2, build(2, wrongPartDocs)));

        Map<String, Map<String, Object>> missingAnswerDocs = fixture();
        missingAnswerDocs.get(q7).remove("correctAnswer");
        assertNotNull(ListeningMockData.validate(2, build(2, missingAnswerDocs)));
    }

    private static int imageCount(List<ListeningMockData.Unit> units) {
        int count = 0;
        for (ListeningMockData.Unit unit : units) {
            if (unit.imageUrl != null && !unit.imageUrl.trim().isEmpty()) count++;
        }
        return count;
    }

    private static void assertIds(List<ListeningMockData.Unit> units, String... ids) {
        assertEquals(ids.length, units.size());
        for (int i = 0; i < ids.length; i++) assertEquals(ids[i], units.get(i).id);
    }

    private static List<ListeningMockData.Unit> units(int part) throws Exception {
        return build(part, fixture());
    }

    private static List<ListeningMockData.Unit> build(int part, Map<String, Map<String, Object>> docs) {
        String prefix = String.format("mock_tests/test01/part%02d/", part);
        List<ListeningMockData.Unit> result = new ArrayList<>();
        for (Map.Entry<String, Map<String, Object>> entry : docs.entrySet()) {
            String path = entry.getKey();
            if (!path.startsWith(prefix)) continue;
            String relative = path.substring(prefix.length());
            if (part <= 2) {
                if (!relative.matches("q\\d+")) continue;
                result.add(ListeningMockData.flatUnit(part, path, entry.getValue()));
            } else if (relative.matches("q\\d+")) {
                List<ListeningMockData.Item> children = new ArrayList<>();
                String childPrefix = path + "/questions/";
                for (Map.Entry<String, Map<String, Object>> child : docs.entrySet()) {
                    if (child.getKey().startsWith(childPrefix)) {
                        children.add(ListeningMockData.item(child.getKey(), child.getValue()));
                    }
                }
                result.add(ListeningMockData.groupedUnit(part, path, entry.getValue(),
                        ListeningMockData.sortItems(children)));
            }
        }
        return ListeningMockData.sortUnits(result);
    }

    private static Map<String, Map<String, Object>> fixture() throws Exception {
        InputStream stream = ListeningMockDataTest.class
                .getResourceAsStream("/mock_listening_test01.tsv");
        assertNotNull("Thiếu fixture offline", stream);
        Map<String, Map<String, Object>> docs = new LinkedHashMap<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String header = reader.readLine();
            assertNotNull(header);
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) continue;
                String[] cells = line.split("\t", -1);
                assertEquals(11, cells.length);
                Map<String, Object> fields = new HashMap<>();
                if (!cells[1].isEmpty()) fields.put("part", Long.parseLong(cells[1]));
                if (!cells[2].isEmpty()) fields.put("questionNumber", Long.parseLong(cells[2]));
                for (int i = 0; i < FIELD_KEYS.length; i++) {
                    if (!cells[3 + i].isEmpty()) fields.put(FIELD_KEYS[i], cells[3 + i]);
                }
                docs.put(cells[0], fields);
            }
        }
        assertEquals(123, docs.size());
        return docs;
    }
}
