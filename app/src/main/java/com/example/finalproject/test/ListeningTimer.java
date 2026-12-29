package com.example.finalproject.test;

import android.content.Context;
import android.content.SharedPreferences;

public class ListeningTimer {
    private static final long TOTAL_TIME = 45 * 60 * 1000L;

    private static SharedPreferences storage(Context context) {
        return context.getSharedPreferences("ListeningTimer", Context.MODE_PRIVATE);
    }

    /** Helper cũ tương thích dữ liệu local; flow Thi thử hiện lấy deadline từ SectionClock. */
    public static void startTimer(Context context, int testId) {
        // Tạo một deadline cố định cho test khi bắt đầu; gọi lại khi quay về hub không reset giờ.
        SharedPreferences pref = storage(context);
        String key = "endTime_" + testId;
        if (!pref.contains(key)) {
            pref.edit().putLong(key, System.currentTimeMillis() + TOTAL_TIME).apply();
        }
    }

    public static long getTimeLeft(Context context, int testId) {
        long endTime = getEndTime(context, testId);
        if (storage(context).getLong("endTime_" + testId, 0) == 0) return TOTAL_TIME;
        return Math.max(0, endTime - System.currentTimeMillis());
    }

    /** Deadline legacy lưu cục bộ; ListeningPartActivity hiện nhận mốc từ attempt trên hub. */
    public static long getEndTime(Context context, int testId) {
        return storage(context).getLong("endTime_" + testId,
                System.currentTimeMillis() + TOTAL_TIME);
    }

    public static void resetTimer(Context context, int testId) {
        // Chỉ dọn timer cục bộ sau khi lượt thi nộp thành công.
        storage(context).edit().remove("endTime_" + testId).apply();
    }
}
