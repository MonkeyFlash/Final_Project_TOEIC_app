package com.example.finalproject.test;

/**
 * Quy tắc audio một lượt: chỉ được thử lại/khởi động audio khi unit chưa từng bắt đầu phát.
 * Thuần Java để kiểm thử offline, không phụ thuộc Android.
 */
final class ListeningAudioPolicy {
    static final String INTERRUPTED_LOCKED_MESSAGE =
            "Audio đã bắt đầu phát nhưng bị gián đoạn; không thể nghe lại.";

    private ListeningAudioPolicy() {}

    /** Chỉ cho phép Thử lại khi audio lỗi/mất focus trước khi bắt đầu phát. */
    static boolean canRetryAfterFailure(boolean audioAlreadyPlayed) {
        // Trạng thái played được lưu bền qua đổi unit/lifecycle, vì vậy lỗi sau khi bắt đầu
        // không thể mở lại lượt nghe bằng nút retry.
        return !audioAlreadyPlayed;
    }

    /** Chỉ được gọi player.play khi unit chưa từng phát audio. */
    static boolean canStartAudio(boolean audioAlreadyPlayed) {
        return !audioAlreadyPlayed;
    }

    /** Lỗi trước khi phát giữ thông báo gốc; đã phát thì chuyển sang thông báo khóa nghe lại. */
    static String failureMessage(String originalMessage, boolean audioAlreadyPlayed) {
        return audioAlreadyPlayed ? INTERRUPTED_LOCKED_MESSAGE : originalMessage;
    }
}
