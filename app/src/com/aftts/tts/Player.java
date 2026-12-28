package com.aftts.tts;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

public class Player {
    @SuppressWarnings("deprecation")
    public static void play(byte[] pcm, int rate) {
        int ch = AudioFormat.CHANNEL_OUT_MONO;
        int min = AudioTrack.getMinBufferSize(rate, ch, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack t = new AudioTrack(AudioManager.STREAM_MUSIC, rate, ch,
                AudioFormat.ENCODING_PCM_16BIT, Math.max(min, 8192), AudioTrack.MODE_STREAM);
        try {
            t.play();
            int off = 0;
            while (off < pcm.length) {
                int n = t.write(pcm, off, pcm.length - off);
                if (n <= 0) break;
                off += n;
            }
        } finally {
            try { t.stop(); } catch (Throwable ignore) {}
            t.release();
        }
    }
}
