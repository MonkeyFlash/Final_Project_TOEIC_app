package com.example.finalproject.test;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ListeningAudioPolicyTest {
    @Test public void allowsRetryBeforeAudioHasStarted() {
        assertTrue(ListeningAudioPolicy.canRetryAfterFailure(false));
        assertTrue(ListeningAudioPolicy.canStartAudio(false));
        assertEquals("Không tải được audio.",
                ListeningAudioPolicy.failureMessage("Không tải được audio.", false));
    }

    @Test public void blocksRetryAndPlaybackAfterAudioHasStarted() {
        assertFalse(ListeningAudioPolicy.canRetryAfterFailure(true));
        assertFalse(ListeningAudioPolicy.canStartAudio(true));
        assertEquals(ListeningAudioPolicy.INTERRUPTED_LOCKED_MESSAGE,
                ListeningAudioPolicy.failureMessage("Không phát được audio.", true));
        assertTrue(ListeningAudioPolicy.INTERRUPTED_LOCKED_MESSAGE
                .contains("không thể nghe lại"));
    }
}
