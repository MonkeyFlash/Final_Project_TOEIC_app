package com.example.finalproject.test;

import android.content.Context;
import android.media.AudioManager;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

@RunWith(AndroidJUnit4.class)
public class MockListeningAudioPlayerAvdTest {
    @Test public void localSyntheticWavePlaysExactlyOnceAndCompletes() throws Exception {
        File audio = syntheticWave(800);
        Probe probe = new Probe();
        MockListeningAudioPlayer player = new MockListeningAudioPlayer(context(), probe);
        try {
            runOnUi(() -> player.play(audio.getAbsolutePath()));
            assertTrue("MediaPlayer should start local WAV; error=" + probe.error.get(),
                    probe.started.await(8, TimeUnit.SECONDS));
            assertTrue("MediaPlayer should complete local WAV", probe.completed.await(8, TimeUnit.SECONDS));
            assertEquals(1, probe.startedCount.get());
            assertEquals(MockListeningAudioPlayer.State.COMPLETED, player.state());
            assertFalse("A completed item must not start again", ListeningAudioPolicy.canStartAudio(true));
        } finally {
            runOnUi(player::release);
            audio.delete();
        }
    }

    @Test public void retryIsAllowedAfterPrePlaybackFailureAndThenPlaysFixture() throws Exception {
        File audio = syntheticWave(500);
        Probe probe = new Probe();
        MockListeningAudioPlayer player = new MockListeningAudioPlayer(context(), probe);
        try {
            runOnUi(() -> player.play(new File(context().getCacheDir(), "missing-media-probe.wav").getAbsolutePath()));
            assertTrue("Missing source should report pre-play failure", probe.failed.await(5, TimeUnit.SECONDS));
            assertTrue(ListeningAudioPolicy.canRetryAfterFailure(false));
            runOnUi(() -> player.play(audio.getAbsolutePath()));
            assertTrue("Retry should begin playback; error=" + probe.error.get(),
                    probe.started.await(8, TimeUnit.SECONDS));
            assertTrue(probe.completed.await(8, TimeUnit.SECONDS));
            assertEquals(1, probe.startedCount.get());
        } finally {
            runOnUi(player::release);
            audio.delete();
        }
    }

    @Test public void injectedFocusLossAfterPlaybackLocksRetry() throws Exception {
        File audio = syntheticWave(5_000);
        Probe probe = new Probe();
        MockListeningAudioPlayer player = new MockListeningAudioPlayer(context(), probe);
        try {
            runOnUi(() -> player.play(audio.getAbsolutePath()));
            assertTrue("MediaPlayer should be playing before focus loss; error=" + probe.error.get(),
                    probe.started.await(8, TimeUnit.SECONDS));
            InstrumentationRegistry.getInstrumentation().runOnMainSync(() -> {
                try {
                    java.lang.reflect.Method callback = MockListeningAudioPlayer.class
                            .getDeclaredMethod("handleFocusChange", int.class);
                    callback.setAccessible(true);
                    callback.invoke(player, AudioManager.AUDIOFOCUS_LOSS_TRANSIENT);
                } catch (ReflectiveOperationException error) {
                    throw new AssertionError(error);
                }
            });
            assertTrue("Focus interruption callback should reach UI listener",
                    probe.focusLost.await(3, TimeUnit.SECONDS));
            assertEquals(MockListeningAudioPlayer.State.FOCUS_LOST, player.state());
            assertFalse(ListeningAudioPolicy.canRetryAfterFailure(true));
            assertFalse(ListeningAudioPolicy.canStartAudio(true));
            assertEquals(ListeningAudioPolicy.INTERRUPTED_LOCKED_MESSAGE,
                    ListeningAudioPolicy.failureMessage("interrupted", true));
        } finally {
            runOnUi(player::release);
            audio.delete();
        }
    }

    @Test public void stalledLocalHttpSourceHitsPlayerLoadTimeout() throws Exception {
        Probe probe = new Probe();
        MockListeningAudioPlayer player = new MockListeningAudioPlayer(context(), probe);
        ServerSocket server = new ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"));
        AtomicReference<Socket> stalledConnection = new AtomicReference<>();
        Thread acceptor = new Thread(() -> {
            try {
                stalledConnection.set(server.accept());
            } catch (Exception ignored) {
                // Test teardown closes the socket if MediaPlayer never connects.
            }
        }, "mock-audio-timeout-probe");
        acceptor.start();
        try {
            runOnUi(() -> player.play("http://127.0.0.1:" + server.getLocalPort() + "/wait"));
            assertTrue("MockListeningAudioPlayer should fire its 25s timeout",
                    probe.failed.await(30, TimeUnit.SECONDS));
            assertTrue(probe.error.get(), probe.error.get().contains("Tải audio quá lâu"));
            assertTrue(ListeningAudioPolicy.canRetryAfterFailure(false));
        } finally {
            runOnUi(player::release);
            server.close();
            Socket socket = stalledConnection.get();
            if (socket != null) socket.close();
            acceptor.join(1_000);
        }
    }

    private static Context context() {
        return InstrumentationRegistry.getInstrumentation().getTargetContext();
    }

    private static void runOnUi(Runnable operation) {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(operation);
    }

    private static File syntheticWave(int durationMs) throws Exception {
        int sampleRate = 22_050;
        int samples = sampleRate * durationMs / 1_000;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream(44 + samples * 2);
        ascii(bytes, "RIFF"); littleInt(bytes, 36 + samples * 2); ascii(bytes, "WAVE");
        ascii(bytes, "fmt "); littleInt(bytes, 16); littleShort(bytes, 1); littleShort(bytes, 1);
        littleInt(bytes, sampleRate); littleInt(bytes, sampleRate * 2); littleShort(bytes, 2);
        littleShort(bytes, 16); ascii(bytes, "data"); littleInt(bytes, samples * 2);
        for (int sample = 0; sample < samples; sample++) {
            double phase = 2 * Math.PI * 440 * sample / sampleRate;
            littleShort(bytes, (int) (Math.sin(phase) * 5_000));
        }
        File file = new File(context().getCacheDir(), "mock-listening-probe.wav");
        try (FileOutputStream output = new FileOutputStream(file)) { output.write(bytes.toByteArray()); }
        return file;
    }

    private static void ascii(ByteArrayOutputStream output, String value) {
        for (byte b : value.getBytes(java.nio.charset.StandardCharsets.US_ASCII)) output.write(b);
    }

    private static void littleInt(ByteArrayOutputStream output, int value) {
        output.write(value & 0xff); output.write(value >>> 8 & 0xff);
        output.write(value >>> 16 & 0xff); output.write(value >>> 24 & 0xff);
    }

    private static void littleShort(ByteArrayOutputStream output, int value) {
        output.write(value & 0xff); output.write(value >>> 8 & 0xff);
    }

    private static final class Probe implements MockListeningAudioPlayer.Listener {
        final CountDownLatch started = new CountDownLatch(1);
        final CountDownLatch completed = new CountDownLatch(1);
        final CountDownLatch failed = new CountDownLatch(1);
        final CountDownLatch focusLost = new CountDownLatch(1);
        final AtomicInteger startedCount = new AtomicInteger();
        final AtomicReference<String> error = new AtomicReference<>("");
        @Override public void onLoading() { }
        @Override public void onPrepared() { }
        @Override public void onPlaying() { startedCount.incrementAndGet(); started.countDown(); }
        @Override public void onProgress(int positionMs, int durationMs) { }
        @Override public void onCompleted() { completed.countDown(); }
        @Override public void onError(String message) { error.set(message); failed.countDown(); }
        @Override public void onFocusLost() { focusLost.countDown(); }
    }
}
