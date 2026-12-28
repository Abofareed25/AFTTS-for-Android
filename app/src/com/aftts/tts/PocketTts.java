package com.aftts.tts;

import android.content.Context;
import com.k2fsa.sherpa.onnx.GenerationConfig;
import com.k2fsa.sherpa.onnx.OfflineTts;
import com.k2fsa.sherpa.onnx.OfflineTtsCallback;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * PocketTTS (sherpa-onnx). English, zero-shot: the voice is whatever the shipped reference clip sounds like.
 * The model is CC BY 4.0 (licence file inside the publisher's archive).
 */
final class PocketTts {
    static final String VOICE_ID = "pocket-en";
    static final String REFERENCE_ASSET = "pocket/reference.wav";

    private PocketTts() {}

    static File dir(Context c) { return new File(new File(c.getFilesDir(), "models"), "pocket"); }

    static boolean installed(Context c) {
        File d = dir(c);
        return new File(d, ".ok").isFile()
                && new File(d, "encoder.onnx").isFile()
                && new File(d, "lm_main.int8.onnx").isFile()
                && new File(d, "lm_flow.int8.onnx").isFile()
                && new File(d, "decoder.int8.onnx").isFile()
                && new File(d, "text_conditioner.onnx").isFile();
    }

    /** Reads the shipped reference clip: mono 16-bit PCM WAV. */
    private static float[] reference(Context c, int[] rateOut) throws IOException {
        InputStream in = c.getAssets().open(REFERENCE_ASSET);
        byte[] raw;
        try {
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) != -1) bos.write(b, 0, n);
            raw = bos.toByteArray();
        } finally { in.close(); }
        if (raw.length < 44 || raw[0] != 'R' || raw[1] != 'I' || raw[2] != 'F' || raw[3] != 'F')
            throw new IOException("Reference clip is not a WAV file");
        int rate = ((raw[24] & 255) | ((raw[25] & 255) << 8) | ((raw[26] & 255) << 16) | ((raw[27] & 255) << 24));
        int channels = (raw[22] & 255) | ((raw[23] & 255) << 8);
        int bits = (raw[34] & 255) | ((raw[35] & 255) << 8);
        if (channels != 1 || bits != 16 || rate < 8000 || rate > 48000)
            throw new IOException("Reference clip must be mono 16-bit PCM");
        int at = 12;
        while (at + 8 <= raw.length) {
            String id = new String(raw, at, 4, "US-ASCII");
            int size = (raw[at + 4] & 255) | ((raw[at + 5] & 255) << 8) | ((raw[at + 6] & 255) << 16) | ((raw[at + 7] & 255) << 24);
            if ("data".equals(id)) {
                int start = at + 8;
                int count = Math.min(size, raw.length - start) / 2;
                float[] out = new float[count];
                for (int i = 0; i < count; i++) {
                    short v = (short) ((raw[start + 2 * i] & 255) | (raw[start + 2 * i + 1] << 8));
                    out[i] = v / 32768f;
                }
                rateOut[0] = rate;
                return out;
            }
            at += 8 + size + (size & 1);
        }
        throw new IOException("Reference clip has no audio data");
    }

    static void speak(Context c, Catalog.Voice v, float speed, String text, Offline.Sink sink) throws TtsException {
        if (!installed(c)) throw new TtsException(TtsException.NO_VOICE, "PocketTTS is not installed");
        try {
            int[] rate = new int[1];
            float[] reference = reference(c, rate);
            OfflineTts tts = Offline.ttsFor(c, v);
            if (sink.stopped()) return;
            sink.start(tts.getSampleRate());
            GenerationConfig gen = new GenerationConfig();
            gen.setReferenceAudio(reference);
            gen.setReferenceSampleRate(rate[0]);
            gen.setSpeed(Float.isFinite(speed) ? Math.max(0.5f, Math.min(3f, speed)) : 1f);
            tts.generateWithConfigAndCallback(text, gen, new OfflineTtsCallback() {
                @Override public Integer invoke(float[] samples) {
                    if (sink.stopped()) return 0;
                    if (samples == null || samples.length == 0) return 1;
                    byte[] pcm = new byte[samples.length * 2];
                    for (int i = 0; i < samples.length; i++) {
                        float f = samples[i];
                        if (f > 1f) f = 1f; else if (f < -1f) f = -1f;
                        int s = Math.round(f * 32767f);
                        pcm[2 * i] = (byte) s;
                        pcm[2 * i + 1] = (byte) (s >> 8);
                    }
                    sink.write(pcm, 0, pcm.length);
                    return sink.stopped() ? 0 : 1;
                }
            });
        } catch (IOException e) {
            throw new TtsException(TtsException.SERVER, "PocketTTS: " + e.getMessage());
        } catch (Throwable t) {
            throw new TtsException(TtsException.SERVER, "PocketTTS: " + t);
        }
    }
}
