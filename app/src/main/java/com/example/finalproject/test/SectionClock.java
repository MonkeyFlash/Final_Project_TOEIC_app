package com.example.finalproject.test;

/**
 * Hai deadline của một lượt thi: Part 1–4 chia sẻ đồng hồ Listening, Part 5–7 chia sẻ Reading.
 * Giá trị 0 nghĩa là section đó chưa bắt đầu.
 */
final class SectionClock {
    static final long LISTENING_MS = 45 * 60_000L;
    static final long READING_MS = 75 * 60_000L;
    final long listeningEnd;
    final long readingEnd;

    SectionClock(long listeningEnd, long readingEnd) {
        this.listeningEnd = listeningEnd;
        this.readingEnd = readingEnd;
    }

    static boolean isListening(int part) {
        if (part < 1 || part > 7) throw new IllegalArgumentException("Part không hợp lệ");
        return part <= 4;
    }

    long deadline(int part) {
        return isListening(part) ? listeningEnd : readingEnd;
    }

    long remaining(int part, long now) {
        long end = deadline(part);
        if (end == 0) return isListening(part) ? LISTENING_MS : READING_MS;
        return Math.max(0, end - now);
    }

    boolean expired(int part, long now) {
        return deadline(part) != 0 && deadline(part) <= now;
    }

    boolean otherRunning(int part, long now) {
        return (isListening(part) ? readingEnd : listeningEnd) > now;
    }

    boolean locked(int part, long now) {
        return expired(part, now) || otherRunning(part, now);
    }

    SectionClock enter(int part, long now, boolean finishOther) {
        // Mỗi section bắt đầu tối đa một lần; chuyển section có thể chốt đồng hồ cũ tại now,
        // nhưng không gia hạn section đã chạy trước đó.
        if (expired(part, now)) throw new IllegalStateException("Phần thi này đã kết thúc.");
        if (otherRunning(part, now) && !finishOther) {
            throw new IllegalStateException("Bạn đang làm phần thi khác.");
        }
        if (deadline(part) != 0) return this;
        if (isListening(part)) {
            return new SectionClock(now + LISTENING_MS, Math.min(now, readingEnd));
        }
        return new SectionClock(Math.min(now, listeningEnd), now + READING_MS);
    }
}
