package com.example.finalproject.listening;

import android.content.Context;
import android.content.SharedPreferences;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Giữ đáp án và unit tiếp theo của full draft Mock nếu Android dừng app giữa chừng. */
public final class ListeningMockCheckpoint {
    private final String bookmark;
    private final SharedPreferences preferences;

    public ListeningMockCheckpoint(Context context) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        bookmark = "t02_full_draft_v1_" + (user == null ? "local" : user.getUid());
        preferences = context.getSharedPreferences("listening_mock", Context.MODE_PRIVATE);
    }

    public static final class State {
        public final int nextUnit;
        public final List<List<String>> answers;

        State(int nextUnit, List<List<String>> answers) {
            this.nextUnit = nextUnit;
            this.answers = answers;
        }
    }

    public State restore(List<ListeningSession> units) throws JSONException {
        // Shape của cấu hình phải còn khớp snapshot; mismatch bị từ chối để không gắn đáp án
        // cũ vào unit/câu khác sau khi định nghĩa full draft được sửa.
        String raw = preferences.getString(bookmark, null);
        JSONObject stored = raw == null ? null : new JSONObject(raw);
        JSONArray values = stored == null ? null : stored.getJSONArray("units");
        if (values != null && values.length() != units.size()) throw new JSONException("Attempt shape changed");
        int nextUnit = stored == null ? 0 : stored.getInt("nextUnit");
        if (nextUnit < 0 || nextUnit > units.size()) throw new JSONException("Invalid attempt position");
        List<List<String>> answers = new ArrayList<>();
        for (int i = 0; i < units.size(); i++) {
            ListeningSession unit = units.get(i);
            JSONArray saved = values == null ? null : values.getJSONArray(i);
            if (saved != null && saved.length() != unit.questions.size()) throw new JSONException("Unit shape changed");
            List<String> selections = new ArrayList<>();
            String allowed = unit.part == 2 ? "ABC" : "ABCD";
            for (int j = 0; j < unit.questions.size(); j++) {
                String letter = saved == null ? "" : saved.getString(j);
                if (letter.length() > 1 || !allowed.contains(letter)) throw new JSONException("Invalid saved option");
                selections.add(letter);
            }
            answers.add(selections);
        }
        return new State(nextUnit, answers);
    }

    public boolean hasSaved() { return preferences.contains(bookmark); }

    public boolean save(int nextUnit, List<List<String>> answers) {
        // Lưu theo nhóm unit rồi commit đồng bộ trước khi lượt chuyển sang audio tiếp theo.
        JSONArray units = new JSONArray();
        for (List<String> group : answers) units.put(new JSONArray(group));
        try {
            JSONObject value = new JSONObject();
            value.put("nextUnit", nextUnit);
            value.put("units", units);
            return preferences.edit().putString(bookmark, value.toString()).commit();
        } catch (JSONException error) {
            return false;
        }
    }

    public boolean clear() { return preferences.edit().remove(bookmark).commit(); }
}
