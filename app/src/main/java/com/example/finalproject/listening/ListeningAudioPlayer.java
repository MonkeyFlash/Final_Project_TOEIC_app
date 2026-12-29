package com.example.finalproject.listening;

import android.content.Context;

import com.example.finalproject.R;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import java.io.IOException;

/**
 * Player của Practice. Activity giữ vị trí theo unit, lớp này quản lý MediaPlayer, audio focus,
 * timeout và tốc độ; đổi câu trong cùng nhóm không tạo một audio mới.
 */
public class ListeningAudioPlayer {
    public interface Listener {
        void state(String message, boolean ready, boolean playing, boolean error);
        void progress(int position, int duration);
        default void completed() {}
        default void focusLost() {}
    }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AudioManager audioManager;
    private final Listener listener;
    private MediaPlayer player;
    private boolean ready;
    private float speed = 1f;
    private int lastPosition;
    private final AudioManager.OnAudioFocusChangeListener focusListener = this::onAudioFocusChange;

    private void onAudioFocusChange(int change) {
        if (change <= 0) {
            pause();
            listener.focusLost();
        }
    }
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (ready && player != null) {
                listener.progress(position(), player.getDuration());
                handler.postDelayed(this, 500);
            }
        }
    };
    private final Context context;
    private final boolean practice;

    private final Runnable timeout = () -> fail(status(R.string.listening_audio_timeout, "Tải audio quá lâu. Kiểm tra mạng rồi thử lại."));

    public ListeningAudioPlayer(Context context, Listener listener) {
        this(context, false, listener);
    }

    ListeningAudioPlayer(Context context, boolean practice, Listener listener) {
        this.context = context;
        this.practice = practice;
        audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        this.listener = listener;
    }

    private String status(int english, String mockText) {
        return practice ? context.getString(english) : mockText;
    }

    public void prepare(String url, int position, float speed) {
        prepare(url, position, speed, false);
    }

    public void prepare(String url, int position, float speed, boolean waitForSeek) {
        // Nạp URL rồi khôi phục vị trí đã lưu trước khi báo sẵn sàng; waitForSeek chờ callback
        // seek để không phát nhầm từ đầu khi Android chưa hoàn tất khôi phục.
        release();
        lastPosition = Math.max(0, position); this.speed = speed;
        MediaPlayer next = new MediaPlayer(); player = next;
        listener.state(status(R.string.listening_audio_loading, "Đang tải audio…"), false, false, false);
        next.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        next.setOnPreparedListener(mp -> {
            if (player != mp) return;
            if (lastPosition > 0 && waitForSeek) {
                mp.setOnSeekCompleteListener(seeked -> {
                    if (player != seeked) return;
                    seeked.setOnSeekCompleteListener(null);
                    if (seeked.getCurrentPosition() <= 0) {
                        fail(status(R.string.listening_audio_restore_failed, "Không khôi phục được vị trí đã nghe. Hãy thử tải lại audio."));
                    } else {
                        notifyReady();
                    }
                });
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    mp.seekTo(Math.min(lastPosition, mp.getDuration()), MediaPlayer.SEEK_CLOSEST);
                } else {
                    mp.seekTo(Math.min(lastPosition, mp.getDuration()));
                }
                return;
            }
            if (lastPosition > 0) mp.seekTo(Math.min(lastPosition, mp.getDuration()));
            notifyReady();
        });
        next.setOnCompletionListener(mp -> {
            if (player != mp) return;
            lastPosition = 0;
            audioManager.abandonAudioFocus(focusListener);
            listener.state(status(R.string.listening_audio_finished, "Đã nghe hết. Có thể phát lại."), true, false, false);
            listener.completed();
        });
        next.setOnErrorListener((mp, what, extra) -> {
            if (player == mp) fail(status(R.string.listening_audio_play_failed, "Không phát được audio. Nhấn thử tải lại."));
            return true;
        });
        try {
            next.setDataSource(url); next.prepareAsync();
            handler.postDelayed(timeout, 25000);
        } catch (IOException | RuntimeException e) { fail(status(R.string.listening_audio_load_failed, "Không tải được audio. Kiểm tra mạng rồi thử lại.")); }
    }

    private void notifyReady() {
        handler.removeCallbacks(timeout);
        ready = true;
        handler.post(tick);
        listener.state(status(R.string.listening_audio_ready, "Audio sẵn sàng. Nhấn ▶ để nghe."), true, false, false);
    }

    public void toggle() {
        if (!ready || player == null) return;
        if (player.isPlaying()) { pause(); return; }
        playOnce();
    }

    public boolean playOnce() {
        // Chỉ báo thành công sau khi đã lấy audio focus và start; caller dùng false để hiện lỗi.
        if (!ready || player == null) return false;
        if (audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            listener.state(status(R.string.listening_audio_busy, "Thiết bị đang sử dụng âm thanh. Vui lòng thử lại."), true, false, false);
            return false;
        }
        try {
            player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed)); player.start();
            listener.state(status(R.string.listening_audio_playing, "Đang phát"), true, true, false);
            return true;
        } catch (RuntimeException e) {
            fail(status(R.string.listening_audio_play_failed, "Không phát được audio. Hãy thử tải lại."));
            return false;
        }
    }

    public void pause() {
        if (ready && player != null && player.isPlaying()) {
            player.pause(); listener.state(status(R.string.listening_audio_paused, "Đã tạm dừng"), true, false, false);
        }
        audioManager.abandonAudioFocus(focusListener);
    }

    public void replay() {
        if (!ready || player == null) return;
        boolean wasPlaying = player.isPlaying(); seek(0);
        if (!wasPlaying) toggle();
    }

    public void seek(int position) {
        if (ready && player != null) {
            lastPosition = Math.max(0, Math.min(position, player.getDuration())); player.seekTo(lastPosition);
        }
    }

    public void setSpeed(float value) {
        speed = value;
        if (!ready || player == null || !player.isPlaying()) return;
        try {
            player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
        } catch (RuntimeException e) { fail(status(R.string.listening_audio_speed_failed, "Không đổi được tốc độ. Hãy tải lại audio.")); }
    }

    public int position() {
        if (ready && player != null) lastPosition = player.getCurrentPosition();
        return lastPosition;
    }
    private void fail(String message) {
        if (ready && player != null) {
            try {
                lastPosition = Math.max(lastPosition, player.getCurrentPosition());
            } catch (IllegalStateException ignored) {
                // Keep the position from the last successful progress callback.
            }
        }
        release();
        listener.state(message, false, false, true);
    }
    public void release() {
        // Giải phóng player/focus khi đổi unit hoặc Activity rời foreground; Activity lưu vị trí.
        handler.removeCallbacksAndMessages(null); ready = false;
        if (player != null) { player.release(); player = null; }
        audioManager.abandonAudioFocus(focusListener);
    }
}
