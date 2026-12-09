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
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/** Ordered snapshot of a practice attempt. Each unit owns its media and transcript. */
public class ListeningAttempt implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final String EXTRA_ID = "listeningAttemptId";
    private static final int[] LIMITS = {0, 6, 25, 13, 10};
    public final int part;
    private final ArrayList<ListeningSession> units;

    public ListeningAttempt(int part, List<ListeningSession> units) {
        this.part = part;
        this.units = new ArrayList<>(units);
    }

    public static ListeningAttempt random(int part, List<ListeningSession> catalog, Random random) {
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

    public int unitCount() { return units.size(); }
    private int questionsPerUnit() { return part <= 2 ? 1 : 3; }
    public int questionCount() { return units.size() * questionsPerUnit(); }
    public int unitIndex(int questionIndex) { return questionIndex / questionsPerUnit(); }
    public ListeningSession unitAt(int questionIndex) { return units.get(unitIndex(questionIndex)); }
    public ListeningSubQuestion questionAt(int index) {
        return unitAt(index).questions.get(index % questionsPerUnit());
    }

    public boolean isValid() {
        if (part < 1 || part > 4 || units.isEmpty() || units.size() > LIMITS[part]) return false;
        HashSet<String> ids = new HashSet<>();
        for (ListeningSession unit : units) {
            if (unit.part != part || !unit.isValid() || !ids.add(unit.documentId)
                    || (unit.draft && units.size() > 1)) return false;
        }
        return true;
    }

    public int[] score(List<String> answers) {
        int[] score = new int[3];
        for (int i = 0; i < units.size(); i++) {
            int start = i * questionsPerUnit();
            List<String> choices = start < answers.size()
                    ? answers.subList(start, Math.min(start + questionsPerUnit(), answers.size()))
                    : Collections.emptyList();
            int[] subtotal = units.get(i).score(choices);
            for (int j = 0; j < score.length; j++) score[j] += subtotal[j];
        }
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
