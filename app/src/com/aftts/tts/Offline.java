package com.aftts.tts;

import android.content.Context;
import com.k2fsa.sherpa.onnx.*;
import java.io.File;

/** Offline synthesis through sherpa-onnx (Piper/VITS, MMS, Kokoro, Nabra, KittenTTS, Matcha-TTS). */
public class Offline {
    public interface Sink {
        void start(int rate);
        void write(byte[] pcm, int off, int len);
        boolean stopped();
        /**
         * Ask the player to change speed itself (the phone's own stretcher, smoother than ours).
         * Returns false when this sink cannot, and the caller stretches the audio instead.
         */
        default boolean speed(float factor) { return false; }
    }

    // Up to two loaded models stay in memory (typically one Arabic and one English voice), each with its own lock,
    // so switching language neither reloads a model nor waits for the other voice.
    private static final java.util.LinkedHashMap<String, OfflineTts> CACHE = new java.util.LinkedHashMap<>(4, 0.75f, true);
    private static final java.util.Map<String, java.util.concurrent.locks.ReentrantLock> LOCKS = new java.util.HashMap<>();
    private static final int MAX_LOADED = 2;

    private static java.util.concurrent.locks.ReentrantLock lockFor(String id) {
        synchronized (LOCKS) {
            java.util.concurrent.locks.ReentrantLock l = LOCKS.get(id);
            if (l == null) { l = new java.util.concurrent.locks.ReentrantLock(); LOCKS.put(id, l); }
            return l;
        }
    }

    /** Evict least recently used models beyond the limit, skipping any that are busy. */
    private static void trim(String keep) {
        synchronized (CACHE) {
            while (CACHE.size() > MAX_LOADED) {
                String victim = null;
                for (String k : CACHE.keySet()) {
                    if (k.equals(keep)) continue;
                    java.util.concurrent.locks.ReentrantLock l = lockFor(k);
                    if (l.tryLock()) {
                        try { try { CACHE.get(k).release(); } catch (Throwable ignore) {} victim = k; } finally { l.unlock(); }
                        break;
                    }
                }
                if (victim == null) return;
                CACHE.remove(victim);
            }
        }
    }

    /** Load the voice's engine ahead of time (no speech). Safe to call from a background thread. */
    public static void warm(Context ctx, String voiceId) {
        try {
            Catalog.Voice v = Catalog.find(voiceId);
            if (v == null) return;
            if (v.type == Catalog.TINYVOCA || v.type == Catalog.PHONON) return;
            if (v.type == Catalog.CADENCE) { Cadence.warm(ctx, v.id); return; }
            if (v.type == Catalog.MMSAR) { MmsTts.warm(ctx); return; }
            if (v.type == Catalog.RHVOICE) { Rhvoice.warm(ctx); return; }
            if (v.type == Catalog.ESPEAK) { Espeak.warm(ctx); return; }
            java.util.concurrent.locks.ReentrantLock l = lockFor(v.id);
            l.lock();
            try { get(ctx, v); } finally { l.unlock(); }
        } catch (Throwable ignore) {}
    }

    private static File firstOnnx(File d, String prefer) {
        File[] fs = d.listFiles();
        File best = null;
        if (fs != null) for (File f : fs) {
            String n = f.getName();
            if (!n.endsWith(".onnx") || n.startsWith("hifigan")) continue;
            if (prefer != null && n.contains(prefer)) return f;
            if (best == null) best = f;
        }
        return best;
    }

    /** The loaded engine for a voice, loading it if needed. Callers must be inside the voice's own lock. */
    static OfflineTts ttsFor(Context ctx, Catalog.Voice v) throws TtsException { return get(ctx, v); }

    /** Caller holds lockFor(v.id). */
    private static OfflineTts get(Context ctx, Catalog.Voice v) throws TtsException {
        synchronized (CACHE) { OfflineTts t = CACHE.get(v.id); if (t != null) return t; }
        File d = ModelStore.dir(ctx, v.id);
        if (!ModelStore.installed(ctx, v.id)) throw new TtsException(TtsException.NO_VOICE, v.name);
        File model = firstOnnx(d, null);
        File data = new File(d, "espeak-ng-data");
        String dataDir = data.isDirectory() ? data.getAbsolutePath() : "";
        String tokens = new File(d, "tokens.txt").getAbsolutePath();
        String lex = new File(d, "lexicon.txt").exists() ? new File(d, "lexicon.txt").getAbsolutePath() : "";
        OfflineTtsModelConfig.Builder mb = OfflineTtsModelConfig.builder()
                .setNumThreads(Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)))
                .setProvider("cpu");
        if (v.type == Catalog.VITS) {
            mb.setVits(OfflineTtsVitsModelConfig.builder().setModel(model.getAbsolutePath()).setTokens(tokens)
                    .setDataDir(dataDir).setLexicon(lex).build());
        } else if (v.type == Catalog.KOKORO) {
            // Kokoro v1.1 refuses to tokenize English without a lexicon; it ships lexicon-us-en.txt and
            // lexicon-gb-en.txt instead of a single lexicon.txt, so hand it both.
            String klex = lex;
            if (klex.isEmpty()) {
                File us = new File(d, "lexicon-us-en.txt"), gb = new File(d, "lexicon-gb-en.txt");
                if (us.exists() && gb.exists()) klex = us.getAbsolutePath() + "," + gb.getAbsolutePath();
                else if (us.exists()) klex = us.getAbsolutePath();
                else if (gb.exists()) klex = gb.getAbsolutePath();
            }
            mb.setKokoro(OfflineTtsKokoroModelConfig.builder().setModel(model.getAbsolutePath())
                    .setVoices(new File(d, "voices.bin").getAbsolutePath()).setTokens(tokens)
                    .setDataDir(dataDir).setLexicon(klex).build());
        } else if (v.type == Catalog.KITTEN) {
            mb.setKitten(OfflineTtsKittenModelConfig.builder().setModel(model.getAbsolutePath())
                    .setVoices(new File(d, "voices.bin").getAbsolutePath()).setTokens(tokens)
                    .setDataDir(dataDir).build());
        } else if (v.type == Catalog.POCKET) {
            mb.setPocket(com.k2fsa.sherpa.onnx.OfflineTtsPocketModelConfig.builder()
                    .setLmFlow(new File(d, "lm_flow.int8.onnx").getAbsolutePath())
                    .setLmMain(new File(d, "lm_main.int8.onnx").getAbsolutePath())
                    .setEncoder(new File(d, "encoder.onnx").getAbsolutePath())
                    .setDecoder(new File(d, "decoder.int8.onnx").getAbsolutePath())
                    .setTextConditioner(new File(d, "text_conditioner.onnx").getAbsolutePath())
                    .setVocabJson(new File(d, "vocab.json").getAbsolutePath())
                    .setTokenScoresJson(new File(d, "token_scores.json").getAbsolutePath())
                    .build());
        } else if (v.type == Catalog.SUPERT) {
            mb.setSupertonic(com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig.builder()
                    .setDurationPredictor(new File(d, "duration_predictor.int8.onnx").getAbsolutePath())
                    .setTextEncoder(new File(d, "text_encoder.int8.onnx").getAbsolutePath())
                    .setVectorEstimator(new File(d, "vector_estimator.int8.onnx").getAbsolutePath())
                    .setVocoder(new File(d, "vocoder.int8.onnx").getAbsolutePath())
                    .setTtsJson(new File(d, "tts.json").getAbsolutePath())
                    .setUnicodeIndexer(new File(d, "unicode_indexer.bin").getAbsolutePath())
                    .setVoiceStyle(new File(d, "voice.bin").getAbsolutePath())
                    .build());
        } else {
            mb.setMatcha(OfflineTtsMatchaModelConfig.builder().setAcousticModel(model.getAbsolutePath())
                    .setVocoder(new File(d, v.vocoderName()).getAbsolutePath()).setTokens(tokens)
                    .setDataDir(dataDir).setLexicon(lex).build());
        }
        OfflineTtsConfig cfg = OfflineTtsConfig.builder().setModel(mb.build()).build();
        try {
            OfflineTts t = new OfflineTts(cfg);
            synchronized (CACHE) { CACHE.put(v.id, t); }
            trim(v.id);
            return t;
        } catch (Throwable t) {
            throw new TtsException(TtsException.SERVER, "load " + v.name + ": " + t);
        }
    }

    private static byte[] toPcm(float[] s) {
        byte[] out = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            float f = s[i];
            if (f > 1f) f = 1f; else if (f < -1f) f = -1f;
            int x = (int) (f * 32767f);
            out[2 * i] = (byte) x;
            out[2 * i + 1] = (byte) (x >> 8);
        }
        return out;
    }

    public static void speak(Context ctx, String voiceId, int speaker, float speed, String text, Sink sink) throws TtsException {
        Catalog.Voice v = Catalog.find(voiceId);
        if (v == null) throw new TtsException(TtsException.NO_VOICE, voiceId);
        if (v.type == Catalog.CADENCE) { Cadence.speak(ctx,v,speed,text,sink);return; }
        if (v.type == Catalog.MMSAR) { MmsTts.speak(ctx,v,speed,text,sink);return; }
        if (v.type == Catalog.POCKET) { PocketTts.speak(ctx,v,speed,text,sink);return; }
        if (v.type == Catalog.PHONON) { Phonon.speak(ctx,v,speed,text,sink);return; }
        if (v.type == Catalog.TINYVOCA) { TinyVoca.speak(ctx,v,speed,text,sink);return; }
        if (v.type == Catalog.FNEURAL) { FasihNeural.speak(ctx,v.id,speed,text,sink);return; }
        if (v.type == Catalog.RHVOICE) { Rhvoice.speak(ctx, ModelStore.engineName(ctx, v), v.lang, speed, text, sink); return; }
        if (v.type == Catalog.ESPEAK) { Espeak.speak(ctx, v.engineName, speed, text, sink); return; }
        java.util.concurrent.locks.ReentrantLock vlock = lockFor(v.id);
        vlock.lock();
        try {
            OfflineTts tts = get(ctx, v);
            try {
                int sid = Math.max(0, Math.min(speaker, Math.max(0, tts.getNumSpeakers() - 1)));
                final int rate = tts.getSampleRate();
                sink.start(rate);
                final boolean[] any = {false};
                GeneratedAudio ga = tts.generateWithCallback(text, sid, speed, samples -> {
                    if (sink.stopped()) return 0;
                    any[0] = true;
                    byte[] b = toPcm(samples);
                    sink.write(b, 0, b.length);
                    return 1;
                });
                if (!any[0] && ga != null && ga.getSamples() != null && !sink.stopped()) {
                    byte[] b = toPcm(ga.getSamples());
                    sink.write(b, 0, b.length);
                }
            } catch (RuntimeException e) { throw new TtsException(TtsException.SERVER, String.valueOf(e));
            } catch (Throwable t) { throw new TtsException(TtsException.SERVER, String.valueOf(t)); }
        } finally { vlock.unlock(); }
    }
}
