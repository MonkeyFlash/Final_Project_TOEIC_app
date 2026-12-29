package com.example.finalproject.test;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;

/**
 * Player cho Listening trong Thi thử: tự tải và phát một lượt, không pause/seek/tua/đổi tốc độ.
 * Lỗi mạng, timeout hoặc audio focus dừng player và báo UI; UI chỉ cho thử lại nếu unit chưa
 * từng bắt đầu phát (xem {@link ListeningAudioPolicy}).
 */
final class MockListeningAudioPlayer {
    enum State { IDLE, LOADING, PREPARED, PLAYING, COMPLETED, ERROR, FOCUS_LOST }

    interface Listener {
        void onLoading();
        void onPrepared();
        void onPlaying();
        void onProgress(int positionMs, int durationMs);
        void onCompleted();
        void onError(String message);
        void onFocusLost();
    }

    private static final long LOAD_TIMEOUT_MS = 25_000L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AudioManager audioManager;
    private final Listener listener;
    private MediaPlayer player;
    private State state = State.IDLE;
    private int generation;
    private Runnable timeout;
    private final AudioManager.OnAudioFocusChangeListener focusListener;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (state != State.PLAYING || player == null) return;
            try {
                listener.onProgress(player.getCurrentPosition(), player.getDuration());
            } catch (IllegalStateException ignored) {
                return;
            }
            handler.postDelayed(this, 250);
        }
    };

    MockListeningAudioPlayer(Context context, Listener listener) {
        Context appContext = context == null ? null : context.getApplicationContext();
        this.audioManager = appContext == null ? null
                : (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
        this.listener = listener;
        this.focusListener = this::handleFocusChange;
    }

    private void abandonFocus() {
        if (audioManager != null) audioManager.abandonAudioFocus(focusListener);
    }

    private void handleFocusChange(int change) {
        if (change > 0) return;
        if (state == State.PLAYING || state == State.PREPARED || state == State.LOADING) {
            generation++;
            state = State.FOCUS_LOST;
            stopPlayer();
            abandonFocus();
            listener.onFocusLost();
        }
    }

    State state() {
        return state;
    }

    /** Bắt đầu tải và tự phát một lần. Gọi lại chỉ khi người dùng bấm "Thử lại" hoặc sang unit mới. */
    void play(String url) {
        // Mỗi lần gọi tạo generation mới; callback của player cũ bị bỏ qua khi đổi unit/retry.
        release();
        final int token = generation;
        state = State.LOADING;
        listener.onLoading();
        MediaPlayer next = new MediaPlayer();
        player = next;
        try {
            next.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            next.setOnPreparedListener(mp -> {
                if (mp != player || token != generation) return;
                cancelTimeout();
                state = State.PREPARED;
                listener.onPrepared();
                startPlaying(mp, token);
            });
            next.setOnCompletionListener(mp -> {
                if (mp != player || token != generation) return;
                cancelTimeout();
                state = State.COMPLETED;
                stopPlayer();
                abandonFocus();
                listener.onCompleted();
            });
            next.setOnErrorListener((mp, what, extra) -> {
                if (mp == player && token == generation) {
                    fail("Không phát được audio. Hãy thử lại.");
                }
                return true;
            });
            next.setDataSource(url);
            next.prepareAsync();
            timeout = () -> {
                if (token == generation && state == State.LOADING) {
                    fail("Tải audio quá lâu. Kiểm tra mạng rồi thử lại.");
                }
            };
            handler.postDelayed(timeout, LOAD_TIMEOUT_MS);
        } catch (Exception e) {
            fail("Không tải được audio. Kiểm tra mạng rồi thử lại.");
        }
    }

    private void startPlaying(MediaPlayer mp, int token) {
        if (mp != player || token != generation) return;
        if (audioManager == null) {
            fail("Không truy cập được âm thanh thiết bị. Vui lòng thử lại.");
            return;
        }
        if (audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            fail("Thiết bị đang sử dụng âm thanh. Vui lòng thử lại.");
            return;
        }
        try {
            mp.start();
            if (mp != player || token != generation) {
                mp.release();
                return;
            }
            state = State.PLAYING;
            listener.onPlaying();
            handler.post(tick);
        } catch (RuntimeException e) {
            fail("Không phát được audio. Hãy thử lại.");
        }
    }

    private void fail(String message) {
        generation++;
        state = State.ERROR;
        stopPlayer();
        abandonFocus();
        listener.onError(message);
    }

    private void cancelTimeout() {
        if (timeout != null) {
            handler.removeCallbacks(timeout);
            timeout = null;
        }
    }

    private void stopPlayer() {
        handler.removeCallbacks(tick);
        cancelTimeout();
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (IllegalStateException ignored) {
                // Player đã ở trạng thái kết thúc.
            }
            try {
                player.release();
            } catch (RuntimeException ignored) {
                // Không có gì để giải phóng thêm.
            }
            player = null;
        }
    }

    /** Nhả player khi rời unit/onStop/onDestroy. Không phát lại và không giữ trạng thái completed. */
    void release() {
        generation++;
        state = State.IDLE;
        stopPlayer();
        abandonFocus();
    }
}
