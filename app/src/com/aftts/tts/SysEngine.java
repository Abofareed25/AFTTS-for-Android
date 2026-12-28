package com.aftts.tts;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Uses the text-to-speech engines installed on the device (e.g. the system default) as voice
 * sources. A source id is "sys:" + the engine's package name. Audio is rendered by the engine to a temporary
 * WAV file through the standard TextToSpeech API and then fed to the same output pipeline as every other voice.
 */
public class SysEngine {
    public static final String PREFIX = "sys:";

    public static class Info {
        public final String pkg, label;
        Info(String p, String l) { pkg = p; label = l; }
    }

    // Asking the package manager for the engines and loading their labels is not free, and every voice
    // picker asks for it. One answer is kept for a minute and reused.
    private static volatile List<Info> CACHE;
    private static volatile long CACHE_AT;

    /** Fills the engine list in the background so the first page that needs it does not wait. */
    public static void warmAsync(final Context ctx) {
        if (CACHE != null) return;
        final Context app = ctx.getApplicationContext();
        Thread t = new Thread(() -> { try { list(app); } catch (Throwable ignore) {} }, "engine-list");
        t.setDaemon(true);
        t.start();
    }

    /** Every installed engine except AFTTS itself. */
    public static List<Info> list(Context ctx) {
        List<Info> cached = CACHE;
        if (cached != null && android.os.SystemClock.elapsedRealtime() - CACHE_AT < 60000) return cached;
        List<Info> out = new ArrayList<>();
        try {
            PackageManager pm = ctx.getPackageManager();
            List<ResolveInfo> rs = pm.queryIntentServices(new Intent("android.intent.action.TTS_SERVICE"), 0);
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (ResolveInfo r : rs) {
                if (r.serviceInfo == null) continue;
                String pkg = r.serviceInfo.packageName;
                if (pkg.equals(ctx.getPackageName()) || !seen.add(pkg)) continue;
                CharSequence l = null;
                try { l = r.loadLabel(pm); } catch (Throwable ignore) {}
                if (l == null || l.length() == 0) {
                    try { l = pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)); } catch (Throwable ignore) {}
                }
                out.add(new Info(pkg, l == null || l.length() == 0 ? pkg : l.toString()));
            }
        } catch (Throwable ignore) {}
        java.util.Collections.sort(out, (a, b) -> a.label.compareToIgnoreCase(b.label));
        List<Info> fixed = java.util.Collections.unmodifiableList(out);
        CACHE = fixed;
        CACHE_AT = android.os.SystemClock.elapsedRealtime();
        return fixed;
    }

    public static boolean installed(Context ctx, String pkg) {
        for (Info i : list(ctx)) if (i.pkg.equals(pkg)) return true;
        return false;
    }

    public static String label(Context ctx, String pkg) {
        for (Info i : list(ctx)) if (i.pkg.equals(pkg)) return i.label;
        return pkg;
    }

    /** Names for the voice pickers, e.g. "Samsung text-to-speech engine (on-device engine)". */
    public static String pickerName(Context ctx, Info i) {
        return i.label + " (" + ctx.getString(R.string.sys_engine_tag) + ")";
    }

    public static String signature(Context ctx) {
        StringBuilder b = new StringBuilder();
        for (Info i : list(ctx)) b.append(i.pkg).append(',');
        return b.toString();
    }

    // ---- one live TextToSpeech instance per engine, used one request at a time ----
    private static final Map<String, TextToSpeech> TTS = new HashMap<>();
    private static final Map<String, Object> LOCKS = new HashMap<>();

    private static Object lockFor(String pkg) {
        synchronized (LOCKS) {
            Object o = LOCKS.get(pkg);
            if (o == null) { o = new Object(); LOCKS.put(pkg, o); }
            return o;
        }
    }

    private static TextToSpeech open(Context ctx, String pkg) throws TtsException {
        TextToSpeech t = TTS.get(pkg);
        if (t != null) return t;
        final CountDownLatch ready = new CountDownLatch(1);
        final int[] status = {TextToSpeech.ERROR};
        final TextToSpeech[] holder = new TextToSpeech[1];
        TextToSpeech made = new TextToSpeech(ctx.getApplicationContext(), s -> { status[0] = s; ready.countDown(); }, pkg);
        holder[0] = made;
        try { ready.await(15, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        if (status[0] != TextToSpeech.SUCCESS) {
            try { made.shutdown(); } catch (Throwable ignore) {}
            throw new TtsException(TtsException.SERVER, "engine " + pkg + " did not start");
        }
        TTS.put(pkg, made);
        return made;
    }

    private static void drop(String pkg) {
        TextToSpeech t = TTS.remove(pkg);
        if (t != null) try { t.shutdown(); } catch (Throwable ignore) {}
    }

    /** Start the engine ahead of time. */
    public static void warm(Context ctx, String pkg) {
        try { synchronized (lockFor(pkg)) { open(ctx, pkg); } } catch (Throwable ignore) {}
    }

    private static void setLang(TextToSpeech t, String lang) {
        try {
            Locale[] cands = lang.equals("ar")
                    ? new Locale[]{new Locale("ar"), new Locale("ar", "SA"), new Locale("ar", "EG")}
                    : new Locale[]{Locale.US, Locale.ENGLISH, Locale.UK};
            for (Locale l : cands) {
                int r = t.setLanguage(l);
                if (r >= TextToSpeech.LANG_AVAILABLE) return;
            }
        } catch (Throwable ignore) {}
    }

    /** lang is "ar" or "en": the language of the text, so the engine picks a matching voice. */
    public static void speak(Context ctx, String pkg, String lang, float rate, String text, Offline.Sink sink) throws TtsException {
        if (!installed(ctx, pkg)) throw new TtsException(TtsException.NO_VOICE, pkg);
        File f = new File(ctx.getCacheDir(), "sys-" + System.nanoTime() + ".wav");
        synchronized (lockFor(pkg)) {
            try {
                TextToSpeech t = open(ctx, pkg);
                setLang(t, lang);
                t.setSpeechRate(Math.max(0.3f, Math.min(3f, rate)));
                final String uid = "u" + System.nanoTime();
                final CountDownLatch done = new CountDownLatch(1);
                final boolean[] ok = {false};
                t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    public void onStart(String id) {}
                    public void onDone(String id) { if (uid.equals(id)) { ok[0] = true; done.countDown(); } }
                    public void onError(String id) { if (uid.equals(id)) done.countDown(); }
                    public void onError(String id, int code) { if (uid.equals(id)) done.countDown(); }
                });
                Bundle params = new Bundle();
                int r = t.synthesizeToFile(text, params, f, uid);
                if (r != TextToSpeech.SUCCESS) { drop(pkg); throw new TtsException(TtsException.SERVER, "engine " + pkg + " refused the text"); }
                long end = System.currentTimeMillis() + 60000;
                boolean fin = false;
                while (System.currentTimeMillis() < end) {
                    if (done.await(100, TimeUnit.MILLISECONDS)) { fin = true; break; }
                    if (sink.stopped()) { try { t.stop(); } catch (Throwable ignore) {} return; }
                }
                if (!fin) { drop(pkg); throw new TtsException(TtsException.SERVER, "engine " + pkg + " timed out"); }
                if (!ok[0]) throw new TtsException(TtsException.SERVER, "engine " + pkg + " failed");
                feed(f, sink);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
            } catch (TtsException e) {
                throw e;
            } catch (Throwable e) {
                throw new TtsException(TtsException.SERVER, "engine " + pkg + ": " + e);
            } finally {
                f.delete();
            }
        }
    }

    private static int le16(byte[] b, int o) { return (b[o] & 255) | ((b[o + 1] & 255) << 8); }
    private static long le32(byte[] b, int o) { return (le16(b, o) | ((long) le16(b, o + 2) << 16)) & 0xFFFFFFFFL; }

    /** Reads a PCM WAV file and writes mono 16-bit samples to the sink. */
    static void feed(File f, Offline.Sink sink) throws Exception {
        try (RandomAccessFile raf = new RandomAccessFile(f, "r")) {
            long len = raf.length();
            if (len < 44) throw new TtsException(TtsException.SERVER, "empty audio");
            byte[] h = new byte[12];
            raf.readFully(h);
            if (h[0] != 'R' || h[1] != 'I' || h[2] != 'F' || h[3] != 'F') throw new TtsException(TtsException.SERVER, "not a WAV file");
            int rate = 0, ch = 1, bits = 16, fmtTag = 1;
            long dataLen = -1;
            byte[] ck = new byte[8];
            while (raf.getFilePointer() + 8 <= len) {
                raf.readFully(ck);
                long sz = le32(ck, 4);
                String id = new String(ck, 0, 4, "ISO-8859-1");
                if (id.equals("fmt ")) {
                    byte[] fm = new byte[(int) Math.min(sz, 40)];
                    raf.readFully(fm);
                    fmtTag = le16(fm, 0); ch = le16(fm, 2); rate = (int) le32(fm, 4); bits = le16(fm, 14);
                    if (fmtTag == 0xFFFE && fm.length >= 26) fmtTag = le16(fm, 24);
                    long skip = sz - fm.length + (sz & 1);
                    if (skip > 0) raf.seek(raf.getFilePointer() + skip);
                } else if (id.equals("data")) {
                    long rest = len - raf.getFilePointer();
                    dataLen = (sz == 0 || sz > rest) ? rest : sz;
                    break;
                } else {
                    raf.seek(raf.getFilePointer() + sz + (sz & 1));
                }
            }
            if (dataLen <= 0 || rate <= 0) throw new TtsException(TtsException.SERVER, "engine produced no audio");
            if (fmtTag != 1 || bits != 16 || ch < 1 || ch > 2)
                throw new TtsException(TtsException.SERVER, "unsupported audio format " + fmtTag + "/" + bits + "/" + ch);
            sink.start(rate);
            int frame = 2 * ch;
            byte[] buf = new byte[frame * 4096];
            long left = dataLen - (dataLen % frame);
            while (left > 0 && !sink.stopped()) {
                int n = (int) Math.min(buf.length, left);
                raf.readFully(buf, 0, n);
                left -= n;
                if (ch == 1) { sink.write(buf, 0, n); continue; }
                byte[] m = new byte[n / 2];
                for (int i = 0, o = 0; i + 3 < n; i += 4, o += 2) {
                    int v = ((short) le16(buf, i) + (short) le16(buf, i + 2)) / 2;
                    m[o] = (byte) v; m[o + 1] = (byte) (v >> 8);
                }
                sink.write(m, 0, m.length);
            }
        }
    }
}
