package com.example.finalproject.test;

import org.junit.Test;
import static org.junit.Assert.*;

public class SectionClockTest {
    private final SectionClock fresh = new SectionClock(0, 0);
    private final long start = 100000L;

    @Test public void eitherSectionCanStart() {
        for (int part = 1; part <= 7; part++) assertFalse(fresh.locked(part, start));
        assertEquals(45 * 60_000L, fresh.remaining(1, start));
        assertEquals(75 * 60_000L, fresh.remaining(7, start));
    }

    @Test public void listeningLocksOnlyReading() {
        SectionClock clock = fresh.enter(4, start, false);
        for (int part = 1; part <= 7; part++) assertEquals(part >= 5, clock.locked(part, start));
        assertSame(clock, clock.enter(1, start + 100, false));
        assertEquals(0, clock.readingEnd);
    }

    @Test public void readingLocksOnlyListeningAndResumesDeadline() {
        SectionClock clock = fresh.enter(5, start, false);
        SectionClock restored = new SectionClock(clock.listeningEnd, clock.readingEnd);
        for (int part = 1; part <= 7; part++) assertEquals(part <= 4, restored.locked(part, start));
        assertEquals(clock.readingEnd, restored.enter(7, start + 5000, false).readingEnd);
        assertEquals(SectionClock.READING_MS - 5000, restored.remaining(6, start + 5000));
    }

    @Test(expected = IllegalStateException.class)
    public void cannotOpenListeningDuringReading() {
        fresh.enter(5, start, false).enter(4, start + 1, false);
    }

    @Test(expected = IllegalStateException.class)
    public void cannotOpenReadingDuringListening() {
        fresh.enter(1, start, false).enter(7, start + 1, false);
    }

    @Test public void expiryUnlocksOtherWithoutStartingItsTimer() {
        SectionClock clock = fresh.enter(2, start, false);
        long expiry = clock.listeningEnd;
        assertTrue(clock.locked(6, expiry - 1));
        assertTrue(clock.locked(3, expiry));
        assertFalse(clock.locked(6, expiry));
        assertEquals(SectionClock.READING_MS, clock.remaining(6, expiry + 500));
        SectionClock reading = clock.enter(6, expiry + 500, false);
        assertTrue(reading.locked(1, reading.readingEnd));
        assertTrue(reading.locked(7, reading.readingEnd));
    }

    @Test(expected = IllegalStateException.class)
    public void confirmedSwitchCannotBeReversed() {
        SectionClock clock = fresh.enter(6, start, false).enter(2, start + 500, true);
        assertEquals(0, clock.remaining(7, start + 500));
        assertEquals(SectionClock.LISTENING_MS, clock.remaining(3, start + 500));
        clock.enter(5, start + 1000, true);
    }
}
