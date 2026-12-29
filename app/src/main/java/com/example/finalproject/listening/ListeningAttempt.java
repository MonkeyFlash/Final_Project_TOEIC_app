package com.example.finalproject.listening;

import android.content.Context;
import android.os.Bundle;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Snapshot có thứ tự của một lượt Luyện Listening. Unit giữ media và transcript; Part 1–2
 * có một câu/unit, Part 3–4 có ba câu/unit, vì vậy chỉ số câu được ánh xạ qua starts().
 */
public class ListeningAttempt implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final String EXTRA_ID = "listeningAttemptId";
    private static final int[] LIMITS = {0, 6, 25, 13, 10};
    public final int part;
    private final ArrayList<ListeningSession> units;
    private transient int[] starts;

    public ListeningAttempt(int part, List<ListeningSession> units) {
        this.part = part;
        this.units = new ArrayList<>(units);
    }

    public static ListeningAttempt random(int part, List<ListeningSession> catalog, Random random) {
        // Bỏ bản nháp, dữ liệu lỗi và ID trùng trước khi xáo trộn; giới hạn được tính theo
        // unit nghe nên Part 3–4 vẫn lấy đủ nhóm ba câu thay vì cắt giữa passage.
        ArrayList<ListeningSession> eligible = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        for (ListeningSession unit : catalog) {
            if (unit.part == part && !unit.draft && unit.isValid() && seen.add(unit.documentId)) {
                eligible.add(unit);
            }
        }
        Collections.shuffle(eligible, random);
        return new ListeningAttempt(part, eligible.subList(0, Math.min(eligible.size(), unitLimit(part))));
    }

    static int unitLimit(int part) { return LIMITS[part]; }
    static int catalogLimit(int part) { return LIMITS[part] * ListeningRepository.YBM_TEST_COUNT; }

    public int unitCount() { return units.size(); }
    int questionsPerUnit() { return unitSize(part); }
    private static int unitSize(int part) { return part <= 2 ? 1 : 3; }
    ListeningSession unit(int unitIndex) { return units.get(unitIndex); }
    boolean multiPart() { return part == 0; }

    // Derive the index from the snapshot so older saved attempts use the same format.
    private int[] starts() {
        // Mảng prefix sum giúp chuyển chỉ số câu sang unit và chỉ số câu con mà không lưu
        // thêm định dạng khác trong snapshot cũ.
        if (starts == null) {
            starts = new int[units.size() + 1];
            for (int i = 0; i < units.size(); i++) {
                starts[i + 1] = starts[i] + unitSize(units.get(i).part);
            }
        }
        return starts;
    }

    public int questionCount() { return starts()[units.size()]; }
    public int unitIndex(int questionIndex) {
        int found = Arrays.binarySearch(starts(), questionIndex);
        return found >= 0 ? found : -found - 2;
    }

    public ListeningSession unitAt(int questionIndex) { return unit(unitIndex(questionIndex)); }
    public ListeningSubQuestion questionAt(int index) {
        int unitIndex = unitIndex(index);
        return unit(unitIndex).questions.get(index - starts()[unitIndex]);
    }

    static String audioPath(String url) {
        try {
            URI uri = URI.create(url).normalize();
            return uri.getAuthority() + uri.getPath();
        } catch (IllegalArgumentException malformed) {
            return url;
        }
    }

    public boolean isValid() {
        if (part < 0 || part > 4 || units.isEmpty()) return false;
        int[] counts = new int[5];
        int previousPart = 0;
        HashSet<String> documents = new HashSet<>();
        HashSet<String> audio = new HashSet<>();
        for (ListeningSession unit : units) {
            if (unit == null || !unit.isValid() || (!multiPart() && unit.part != part)
                    || unit.part < previousPart || ++counts[unit.part] > catalogLimit(unit.part)
                    || !documents.add(unit.part + "/" + unit.documentId)
                    || (unit.draft && (multiPart() || units.size() > 1))) return false;
            if (multiPart() && (ListeningYbm.number(unit.documentId, null) == 0
                    || !audio.add(audioPath(unit.audioUrl)))) return false;
            previousPart = unit.part;
        }
        return true;
    }

    int questionStatus(int index, List<String> answers) {
        String answer = index < answers.size() ? answers.get(index) : null;
        if (answer == null || answer.length() != 1
                || !(unitAt(index).part == 2 ? "ABC" : "ABCD").contains(answer)) return 2;
        return answer.equals(questionAt(index).correctAnswer) ? 0 : 1;
    }

    ListeningAttempt retry(List<String> answers, boolean mistakesOnly) {
        ArrayList<ListeningSession> selected = new ArrayList<>();
        int[] offsets = starts();
        for (int unit = 0; unit < units.size(); unit++) {
            boolean include = !mistakesOnly;
            for (int i = offsets[unit]; !include && i < offsets[unit + 1]; i++) {
                include = questionStatus(i, answers) != 0;
            }
            if (include) selected.add(units.get(unit));
        }
        return new ListeningAttempt(part, selected);
    }

    public int[] score(List<String> answers) {
        int[] score = new int[3];
        for (int i = 0; i < questionCount(); i++) score[questionStatus(i, answers)]++;
        return score;
    }

    public String save(Context context) throws IOException {
        String id = UUID.randomUUID().toString();
        File file = file(context, id);
        File directory = file.getParentFile();
        if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create snapshot directory");
        AtomicFile atomic = new AtomicFile(file);
        FileOutputStream stream = atomic.startWrite();
        try {
            ObjectOutputStream writer = new ObjectOutputStream(stream);
            writer.writeObject(this);
            writer.flush();
            atomic.finishWrite(stream);
        } catch (IOException error) {
            atomic.failWrite(stream);
            throw error;
        }
        return id;
    }

    static void discard(Context context, String id) {
        if (id != null && id.matches("[a-f0-9-]{36}")) new AtomicFile(file(context, id)).delete();
    }

    private static File file(Context context, String id) {
        return new File(new File(context.getCacheDir(), "listening-attempts"), id);
    }

    public static ListeningAttempt read(Context context, Bundle input) {
        if (input == null) return null;
        String id = input.getString(EXTRA_ID);
        if (id == null) {
            Object legacy = input.getSerializable("session");
            if (!(legacy instanceof ListeningSession)) return null;
            ListeningSession unit = (ListeningSession) legacy;
            return new ListeningAttempt(unit.part, Collections.singletonList(unit));
        }
        if (!id.matches("[a-f0-9-]{36}")) return null;
        try (ObjectInputStream reader = new ObjectInputStream(new AtomicFile(file(context, id)).openRead())) {
            Object value = reader.readObject();
            return value instanceof ListeningAttempt ? (ListeningAttempt) value : null;
        } catch (IOException | ClassNotFoundException error) {
            return null;
        }
    }
}
