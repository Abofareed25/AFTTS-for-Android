package com.aftts.tts;

import android.content.Context;
import android.content.SharedPreferences;

/** Chooses the source (Gemini or an offline voice) for a language and speaks, applying rate, pitch and volume. */
public class Synth {
    public static String langOf(String l) {
        if (l == null) return "en";
        l = l.toLowerCase();
        return (l.equals("ar") || l.equals("ara") || l.startsWith("ar")) ? "ar" : "en";
    }

    /** Arabic if the text has mostly Arabic letters, else English. */
    public static String langOfText(String t) {
        int ar = 0, lat = 0;
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (c >= 0x0600 && c <= 0x06FF) ar++; else if (Character.isLetter(c)) lat++;
        }
        return ar > lat ? "ar" : "en";
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    /** sysRate and sysPitch are multipliers from the system request (1 = normal); they combine with the app sliders. */
    /** Builds the reading configuration, dropping any chosen offline voice that is no longer installed. */
    static Reader.Cfg cfg(Context ctx, SharedPreferences p) {
        Reader.Cfg c = new Reader.Cfg();
        String ar = Prefs.src(p, "ar"), en = Prefs.src(p, "en");
        c.retainedOffline = lang -> recoverRemoved(ctx, p, lang);
        c.srcAr = RemovedVoice.source(ar) ? c.retainedOffline.apply("ar") : usable(ctx, ar, null);
        c.srcEn = RemovedVoice.source(en) ? c.retainedOffline.apply("en") : usable(ctx, en, null);
        c.emoji = readingSource(ctx, Prefs.rpVoice(p, Prefs.K_RP_EMOJI));
        c.number = readingSource(ctx, Prefs.rpVoice(p, Prefs.K_RP_NUMBER));
        c.punct = readingSource(ctx, Prefs.rpVoice(p, Prefs.K_RP_PUNCT));
        c.level = Prefs.punctLevel(p);
        c.arFasihEmoji = emoji -> Fdict.emojiName(ctx,emoji);
        return c;
    }

    static String recoverRemoved(Context ctx, SharedPreferences p, String lang) {
        return RemovedVoice.recover(lang, Prefs.src(p, lang), Catalog.ALL, id -> ModelStore.installed(ctx, id));
    }

    private static String readingSource(Context ctx, String source) {
        return RemovedVoice.source(source) ? RemovedVoice.OFFLINE_ONLY : usable(ctx, source, Reader.AUTO);
    }

    private static String usable(Context ctx, String src, String fallback) {
        if (src.startsWith("off:") && fallback != null && !ModelStore.installed(ctx, src.substring(4))) return fallback;
        if (src.startsWith(SysEngine.PREFIX) && !SysEngine.installed(ctx, src.substring(SysEngine.PREFIX.length())))
            return fallback != null ? fallback : "gemini"; // the device engine was uninstalled
        return src;
    }

    /** Output stage shared by all segments: one sample rate for the whole request, so segments from voices with different rates are converted. */
    private static class Mix implements Offline.Sink {
        final Offline.Sink sink;
        int target = 0;
        Dsp.Resampler rs;
        int segRate;
        boolean first = true;
        Mix(Offline.Sink s) { sink = s; }
        public void start(int rate) {
            if (target == 0) { target = rate; sink.start(rate); }
            segRate = rate;
            rs = rate != target ? new Dsp.Resampler(rate / (double) target) : null;
            if (!first) { // short gap between segments
                byte[] gap = new byte[(target * 40 / 1000) * 2];
                sink.write(gap, 0, gap.length);
            }
            first = false;
        }
        public void write(byte[] pcm, int off, int len) {
            if (rs == null) { sink.write(pcm, off, len); return; }
            short[] s = rs.process(Dsp.toShorts(pcm, off, len));
            if (s.length == 0) return;
            byte[] b = Dsp.toBytes(s, 1f);
            sink.write(b, 0, b.length);
        }
        public boolean stopped() { return sink.stopped(); }
    }

    /**
     * Speaks mixed Arabic / English text. The text is split into Arabic, English, number, emoji and punctuation
     * pieces; each piece is spoken by the voice chosen for it. lang is only a hint for text with no letters at all.
     */
    public static void speak(Context ctx, String text, String lang, float sysRate, float sysPitch, final Offline.Sink sink) throws TtsException {
        speak(ctx, text, lang, sysRate, sysPitch, null, sink);
    }

    /** forceVoice: an installed voice id chosen in the system voice list; it overrides the app's choice for that voice's language. */
    public static void speak(Context ctx, String text, String lang, float sysRate, float sysPitch, String forceVoice, final Offline.Sink sink) throws TtsException {
        SharedPreferences p = Prefs.get(ctx);
        Reader.Cfg cfg = cfg(ctx, p);
        if (RemovedVoice.id(forceVoice)) {
            cfg.srcAr = cfg.retainedOffline.apply("ar");
            cfg.srcEn = cfg.retainedOffline.apply("en");
            cfg.emoji = cfg.number = cfg.punct = RemovedVoice.OFFLINE_ONLY;
        } else if (forceVoice != null) {
            Catalog.Voice fv = Catalog.find(forceVoice);
            if (fv != null) {
                if (fv.lang.equals("ar")||fv.bilingual) cfg.srcAr="off:"+forceVoice;
                if (fv.lang.equals("en")||fv.bilingual) cfg.srcEn="off:"+forceVoice;
            }
        }
        java.util.List<Reader.Chunk> chunks = Reader.plan(text, lang, cfg);
        Mix mix = new Mix(sink);
        final int n = chunks.size();
        if (n == 0) return;
        // Warm every engine this request needs, in the background, so a language switch finds both ready.
        java.util.Set<String> seen = new java.util.HashSet<>();
        boolean arabicText = false;
        for (Reader.Chunk c : chunks) {
            if (c.src.startsWith("off:") && seen.add(c.src)) {
                final String vid = c.src.substring(4);
                final Context app = ctx.getApplicationContext();
                Thread t = new Thread(() -> Offline.warm(app, vid), "warm-" + vid);
                t.setDaemon(true); t.start();
            }
            if (c.src.startsWith(SysEngine.PREFIX) && seen.add(c.src)) {
                final String pkg = c.src.substring(SysEngine.PREFIX.length());
                final Context app2 = ctx.getApplicationContext();
                Thread t2 = new Thread(() -> SysEngine.warm(app2, pkg), "warm-sys");
                t2.setDaemon(true); t2.start();
            }
            if (Diacritizer.hasArabic(c.text.toString())) arabicText = true;
        }
        if (arabicText) Diacritizer.warm(ctx);
        // Pipeline: the next chunk is synthesized by its own voice while the current one plays, so a switch
        // between Arabic and English does not add the synthesis time of the next piece to the gap.
        final Pipe[] pipes = new Pipe[n];
        final boolean[] cancelled = {false};
        try {
            for (int i = 0; i < n; i++) {
                if (sink.stopped()) break;
                start(ctx, chunks, i, pipes, sysRate, sysPitch, sink, cancelled);
                // a different voice can synthesize now; the same voice would only queue behind this one
                if (i + 1 < n && !chunks.get(i + 1).src.equals(chunks.get(i).src))
                    start(ctx, chunks, i + 1, pipes, sysRate, sysPitch, sink, cancelled);
                pipes[i].drainInto(mix);
            }
        } finally {
            cancelled[0] = true;
        }
    }

    private static void start(final Context ctx, final java.util.List<Reader.Chunk> chunks, final int i, final Pipe[] pipes,
                              final float sysRate, final float sysPitch, final Offline.Sink real, final boolean[] cancelled) {
        if (pipes[i] != null) return;
        final Pipe pipe = new Pipe(real, cancelled);
        pipes[i] = pipe;
        final Reader.Chunk c = chunks.get(i);
        Thread t = new Thread(() -> {
            try { speakOne(ctx, c.text.toString(), c.src, sysRate, sysPitch, pipe); pipe.finish(null); }
            catch (Throwable e) { pipe.finish(e); }
        }, "synth-" + i);
        t.setDaemon(true);
        t.start();
    }

    /** Hands audio from a synthesis thread to the playing thread as it is produced. */
    private static class Pipe implements Offline.Sink {
        private static final Object END = new Object();
        final java.util.concurrent.LinkedBlockingQueue<Object> q = new java.util.concurrent.LinkedBlockingQueue<>();
        final Offline.Sink real; final boolean[] cancelled;
        volatile Throwable error;
        Pipe(Offline.Sink r, boolean[] c) { real = r; cancelled = c; }
        public void start(int rate) { q.add(Integer.valueOf(rate)); }
        public void write(byte[] pcm, int off, int len) { q.add(java.util.Arrays.copyOfRange(pcm, off, off + len)); }
        public boolean stopped() { return cancelled[0] || real.stopped(); }
        void finish(Throwable e) { error = e; q.add(END); }
        void drainInto(Offline.Sink mix) throws TtsException {
            try {
                while (true) {
                    Object o = q.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS);
                    if (o == null) { if (real.stopped()) return; continue; }
                    if (o == END) break;
                    if (o instanceof Integer) mix.start((Integer) o);
                    else { byte[] b = (byte[]) o; mix.write(b, 0, b.length); }
                }
            } catch (InterruptedException ie) { Thread.currentThread().interrupt(); return; }
            Throwable e = error;
            if (e != null) {
                if (e instanceof TtsException) throw (TtsException) e;
                throw new TtsException(TtsException.SERVER, String.valueOf(e));
            }
        }
    }

    static void speakOne(Context ctx, String text, String src, float sysRate, float sysPitch, final Offline.Sink sink) throws TtsException {
        if (RemovedVoice.UNAVAILABLE.equals(src))
            throw new TtsException(TtsException.NO_VOICE, ctx.getString(R.string.removed_voice_no_offline));
        SharedPreferences p = Prefs.get(ctx);
        final float rate = clamp(Prefs.rate(p) * sysRate, 0.3f, 5f);
        final float pitch = clamp(Prefs.pitch(p) * sysPitch, 0.5f, 2f);
        final float vol = Prefs.vol(p);
        final Dsp.Resampler rs = (Math.abs(pitch - 1f) > 0.02f) ? new Dsp.Resampler(pitch) : null;
        Offline.Sink out = new Offline.Sink() {
            public void start(int r) { sink.start(r); }
            public void write(byte[] pcm, int off, int len) {
                short[] s = Dsp.toShorts(pcm, off, len);
                if (rs != null) s = rs.process(s);
                if (s.length == 0) return;
                byte[] b = Dsp.toBytes(s, vol);
                sink.write(b, 0, b.length);
            }
            public boolean stopped() { return sink.stopped(); }
        };
        if (src.startsWith(SysEngine.PREFIX)) {
            SysEngine.speak(ctx, src.substring(SysEngine.PREFIX.length()), langOfText(text), rs != null ? rate / pitch : rate, text, out);
            return;
        }
        if (src.startsWith("off:")) {
            String vid = src.substring(4);
            Offline.speak(ctx, vid, Prefs.spkFor(p, vid), rs != null ? rate / pitch : rate, text, out);
            return;
        }
        GeminiClient.Audio a;
        a = GeminiClient.synthesize(ctx, text);
        double tempo = rate / (rs != null ? pitch : 1f);
        if (Math.abs(tempo - 1) >= 0.03) {
            byte[] b = Dsp.toBytes(Dsp.stretch(Dsp.toShorts(a.pcm, 0, a.pcm.length), tempo), 1f);
            a.pcm = b;
        }
        out.start(a.sampleRate);
        int off = 0;
        while (off < a.pcm.length && !out.stopped()) {
            int n = Math.min(8192, a.pcm.length - off);
            out.write(a.pcm, off, n);
            off += n;
        }
    }
}
