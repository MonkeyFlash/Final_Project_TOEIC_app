package com.example.finalproject.listening;

import java.util.Locale;

/** Presentation numbering for YBM only. Optional metadata never changes a document key. */
final class ListeningYbm {
    private ListeningYbm() {}

    static int number(String id, Object declaredNumber) {
        if (id == null || !id.matches("t(?:1[1-9]|20)_[0-9]{3}")) return 0;
        int expected = Integer.parseInt(id.substring(1, 3)) - 10;
        if ((declaredNumber instanceof Long || declaredNumber instanceof Integer)
                && ((Number) declaredNumber).longValue() == expected) {
            return ((Number) declaredNumber).intValue();
        }
        return expected;
    }

    static String label(int number) {
        return number > 0 ? String.format(Locale.ROOT, "Đề %02d", number) : "";
    }
}
