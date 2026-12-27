package com.example.finalproject.listening;

import java.util.Locale;

/** Presentation numbering for YBM only. Optional metadata never changes a document key. */
final class ListeningYbm {
    private ListeningYbm() {}

    // Canonical ids are t01-t10; legacy t11-t20 stay readable during the rename transition.
    static int number(String id, Object declaredNumber) {
        Integer prefix = prefix(id);
        if (prefix == null) return 0;
        int expected = prefix <= 10 ? prefix : prefix - 10;
        if ((declaredNumber instanceof Long || declaredNumber instanceof Integer)
                && ((Number) declaredNumber).longValue() == expected) {
            return ((Number) declaredNumber).intValue();
        }
        return expected;
    }

    /** Maps a legacy t11-t20 id onto its canonical t01-t10 key; other ids pass through. */
    static String canonicalId(String id) {
        Integer prefix = prefix(id);
        if (prefix == null || prefix <= 10) return id;
        return String.format(Locale.ROOT, "t%02d_%s", prefix - 10, id.substring(4));
    }

    private static Integer prefix(String id) {
        if (id == null || !id.matches("t(?:0[1-9]|1[0-9]|20)_[0-9]{3}")) return null;
        return Integer.valueOf(id.substring(1, 3));
    }

    static String label(int number) {
        return number > 0 ? String.format(Locale.ROOT, "Đề %02d", number) : "";
    }
}
