package com.example.finalproject.listening;

import android.content.Context;
import com.example.finalproject.R;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/** Local QA definition. Media and source question IDs still resolve from Firestore. */
public final class ListeningMockDefinition {
    private ListeningMockDefinition() {}

    public static List<ListeningMockWindow> readFullDraft(Context context) throws IOException, JSONException {
        StringBuilder json = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                context.getResources().openRawResource(R.raw.listening_mock_t02_draft), StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) json.append(line);
        }
        JSONArray units = new JSONObject(json.toString()).getJSONArray("units");
        ArrayList<ListeningMockWindow> result = new ArrayList<>();
        HashSet<String> mediaUrls = new HashSet<>();
        int expected = 1;
        for (int i = 0; i < units.length(); i++) {
            JSONObject unit = units.getJSONObject(i);
            int part = unit.getInt("part");
            String id = unit.getString("documentId"), url = unit.getString("audioUrl");
            int duration = unit.getInt("durationMs");
            if (part != partAt(expected) || !id.equals(String.format(Locale.ROOT, "t02_%03d", expected))
                    || !url.startsWith("https://") || !mediaUrls.add(url) || duration <= 0) {
                throw new JSONException("Invalid Listening unit at question " + expected);
            }
            JSONArray questions = unit.getJSONArray("questions");
            int count = part <= 2 ? 1 : 3;
            if (questions.length() != count) throw new JSONException("Unexpected unit size");
            int[] starts = new int[count];
            List<ListeningSubQuestion> overrides = new ArrayList<>();
            int previousClose = 0;
            for (int j = 0; j < count; j++, expected++) {
                JSONObject row = questions.getJSONObject(j);
                int open = row.getInt("opensAtMs"), close = row.getInt("closesAtMs");
                if (row.getInt("questionNumber") != expected || partAt(expected) != part
                        || open != previousClose || close <= open || close > duration
                        || (j == count - 1 && close != duration)) throw new JSONException("Invalid answer window");
                starts[j] = open;
                previousClose = close;
                overrides.add(readQuestion(row, expected, part));
            }
            result.add(new ListeningMockWindow(part, id, expected - count, duration, url,
                    unit.optString("imageUrl"), overrides, starts));
        }
        if (expected != 101 || result.size() != 54) throw new JSONException("Incomplete Listening test");
        return Collections.unmodifiableList(result);
    }

    private static ListeningSubQuestion readQuestion(JSONObject row, int number, int part)
            throws JSONException {
        JSONArray options = row.getJSONArray("options");
        String answer = row.getString("correctAnswer");
        String stem = row.getString("question");
        String allowed = part == 2 ? "ABC" : "ABCD";
        if (options.length() != allowed.length() || answer.length() != 1 || !allowed.contains(answer)
                || stem.trim().isEmpty()) throw new JSONException("Invalid drafted question " + number);
        if (part >= 3) {
            HashSet<String> unique = new HashSet<>();
            for (int i = 0; i < options.length(); i++) {
                String choice = options.getString(i).trim();
                if (choice.isEmpty() || !unique.add(choice)) throw new JSONException("Invalid option");
            }
        }
        ListeningSubQuestion q = new ListeningSubQuestion();
        q.id = String.format(Locale.ROOT, "%03d", number);
        q.questionNumber = number;
        q.question = stem;
        q.optionA = options.getString(0);
        q.optionB = options.getString(1);
        q.optionC = options.getString(2);
        q.optionD = part == 2 ? "" : options.getString(3);
        q.correctAnswer = answer;
        return q;
    }

    private static int partAt(int number) {
        if (number <= 6) return 1;
        if (number <= 31) return 2;
        if (number <= 70) return 3;
        return 4;
    }
}
