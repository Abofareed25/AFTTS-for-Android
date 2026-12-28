package com.aftts.tts;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * eSpeak NG 1.52 (GPL-3.0, espeak-ng.org): formant synthesis for about 100 languages.
 * The Android library is built from upstream 1.52.0 with synchronous PCM retrieval.
 * Languages the RHVoice/offline voices do not cover are spoken by
 * eSpeak directly; Arabic and English eSpeak voices are also selectable like any other voice.
 */
public class Espeak {
    private static final boolean LIB;
    static {
        boolean ok;
        try { System.loadLibrary("espeak_jni"); ok = true; }
        catch (Throwable t) { android.util.Log.w("AFTTS", "espeak_jni failed to load", t); ok = false; }
        LIB = ok;
    }

    interface RSink { boolean start(int rate); boolean write(short[] pcm); }

    private static native synchronized void init(String dataPath);
    private static native synchronized String[] voices();
    private static native synchronized void speak(String text, String voice, double rate, RSink sink);

    private static native synchronized byte[] textToIpaNative(byte[] utf8);
    private static boolean tinyBridge;
    private static boolean ready = false;

    static synchronized void prepareTinyVoca(Context c) throws IOException {
        if (!LIB) throw new IOException("eSpeak support library is unavailable");
        try {
            if (!tinyBridge) { System.loadLibrary("tiny_ipa"); tinyBridge = true; }
            ensureData(c);
            if (!ready) { init(dataDir(c).getAbsolutePath()); ready = true; }
        } catch (LinkageError | RuntimeException e) { throw new IOException("Tiny-voca English phonemes could not start", e); }
    }

    static synchronized String tinyVocaIpa(Context c,String text) throws IOException {
        prepareTinyVoca(c);
        byte[] ipa=textToIpaNative(text.replace('\u0000',' ').getBytes(java.nio.charset.StandardCharsets.UTF_8));
        if (ipa==null) throw new IOException("Tiny-voca English phonemes could not read the input");
        return new String(ipa,java.nio.charset.StandardCharsets.UTF_8);
    }
    private static Set<String> langs; // ISO-639-1 codes the loaded engine reports

    public static File dataDir(Context c) { return new File(c.getFilesDir(), "espeak"); }

    /**
     * The eSpeak voices share one engine and one set of data files, but each voice keeps its own
     * installed state, so installing or deleting Arabic never touches English and the other way round.
     */
    public static boolean installed(Context c) { return installed(c, null); }

    /** Whether this eSpeak voice (ar, en, ...) is installed; the data behind it is shared. */
    public static synchronized boolean installed(Context c, String lang) {
        File root = dataDir(c);
        if (!root.isDirectory()) return false;
        if (lang == null) return anyVoice(root) || new File(root, ".installed").exists();
        migrateSharedMarker(root);
        return new File(root, ".installed-" + lang).exists();
    }

    private static boolean anyVoice(File root) {
        File[] kids = root.listFiles();
        if (kids != null) for (File f : kids) if (f.getName().startsWith(".installed-")) return true;
        return false;
    }

    /** Builds from before the split had one marker for every voice: keep both voices as they were. */
    private static void migrateSharedMarker(File root) {
        File old = new File(root, ".installed");
        if (!old.exists()) return;
        try {
            new File(root, ".installed-ar").createNewFile();
            new File(root, ".installed-en").createNewFile();
            old.delete();
        } catch (IOException ignore) {}
    }

    /** The "download" for a built-in eSpeak voice: extract the bundled data once and mark this voice. */
    public static synchronized void installData(Context c, String lang) throws IOException {
        File root = dataDir(c);
        root.mkdirs();
        migrateSharedMarker(root);
        File stamp = new File(root, ".espeak-v1");
        if (!stamp.exists() || !new File(root, "espeak-ng-data").isDirectory()) {
            deleteTree(new File(root, "espeak-ng-data"));
            copyAssets(c, "espeak-ng-data", new File(root, "espeak-ng-data"));
            stamp.createNewFile();
        }
        new File(root, ".installed-" + lang).createNewFile();
        ready = false;
        langs = null;
    }

    /** The "delete" for one eSpeak voice: its own state goes; the shared data stays while any voice uses it. */
    public static synchronized void uninstallData(Context c, String lang) {
        File root = dataDir(c);
        migrateSharedMarker(root);
        new File(root, ".installed-" + lang).delete();
        if (!anyVoice(root) && !TinyVoca.englishInstalled(c)) { deleteTree(root); ready = false; }
        langs = null;
    }

    /** Start the engine, when installed. Never auto-installs: the user enables eSpeak on its settings screen. */
    public static synchronized void warm(Context ctx) {
        if (!LIB) return;
        try {
            if (!installed(ctx)) return;
            ensureData(ctx);
            if (!ready) {
                init(dataDir(ctx).getAbsolutePath());
                ready = true;
                int n = 0;
                try { n = voices().length; } catch (Throwable ignore) {}
                android.util.Log.i("AFTTS", "eSpeak started, " + n + " voices, data " + dataDir(ctx).getAbsolutePath());
            }
        } catch (Throwable t) { android.util.Log.w("AFTTS", "eSpeak unavailable", t); }
    }

    /** One-line engine status for the eSpeak settings screen: start the engine, count its voices,
        and say exactly what failed when it does not start. Never throws. */
    public static String selfCheck(Context ctx) {
        if (!LIB) return "eSpeak native library failed to load on this device (see logcat tag AFTTS)";
        if (!installed(ctx)) return "eSpeak is not installed yet. Tap Download to enable it (bundled in the app, no internet needed).";
        try {
            warm(ctx);
            if (!ready) return "eSpeak engine did not start (see logcat tag AFTTS)";
            String[] vs = voices();
            java.util.Set<String> ls = languages(ctx);
            return "eSpeak OK: " + vs.length + " voices, " + (ls == null ? 0 : ls.size()) + " languages, data "
                    + dataDir(ctx).getAbsolutePath();
        } catch (Throwable t) {
            return "eSpeak error: " + t.getClass().getSimpleName() + ": " + t;
        }
    }

    private static void ensureData(Context c) throws IOException {
        File root = dataDir(c);
        File stamp = new File(root, ".espeak-v1");
        if (stamp.exists()) return;
        deleteTree(new File(root, "espeak-ng-data"));
        copyAssets(c, "espeak-ng-data", new File(root, "espeak-ng-data"));
        root.mkdirs();
        stamp.createNewFile();
    }

    private static void deleteTree(File f) {
        File[] k = f.listFiles();
        if (k != null) for (File x : k) deleteTree(x);
        f.delete();
    }

    static void copyAssets(Context c, String path, File out) throws IOException {
        String[] kids = c.getAssets().list(path);
        if (kids == null) return;
        if (kids.length == 0) {
            out.getParentFile().mkdirs();
            InputStream in = c.getAssets().open(path);
            FileOutputStream os = new FileOutputStream(out);
            try {
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) != -1) os.write(b, 0, n);
            } finally { os.close(); in.close(); }
            return;
        }
        out.mkdirs();
        for (String k : kids) copyAssets(c, path + "/" + k, new File(out, k));
    }

    /** ISO-639-1 codes of every language the engine reports. Null when the engine failed to load. */
    public static synchronized Set<String> languages(Context ctx) {
        if (!installed(ctx)) return null;
        if (langs != null) return langs;
        warm(ctx);
        if (!ready) return null;
        try {
            Set<String> out = new LinkedHashSet<>();
            for (String row : voices()) {
                String[] f = row.split("\t");
                if (f.length < 3) continue;
                // languages field: comma separated, possibly with dialect suffixes (e.g. "en-gb")
                for (String l : f[2].split(",")) {
                    l = l.trim();
                    if (l.length() >= 2) out.add(l.substring(0, 2));
                }
            }
            langs = out;
        } catch (Throwable ignore) {}
        return langs;
    }

    /** True when eSpeak has a voice for this ISO-639-3 or ISO-639-1 code ("fra"/"fr"). */
    public static boolean supports(Context ctx, String lang3) {
        if (lang3 == null) return false;
        Set<String> ls = languages(ctx);
        if (ls == null) return false;
        String iso1 = lang3.length() == 2 ? lang3 : new java.util.Locale(lang3).getLanguage();
        return ls.contains(iso1);
    }

    /** The ISO-639-1 code used to pick the eSpeak voice for a request language. */
    public static String iso1(String lang3) {
        if (lang3 == null) return "en";
        return lang3.length() == 2 ? lang3 : new java.util.Locale(lang3).getLanguage();
    }

    /** Speak text with an eSpeak voice (ISO-639-1 voice name like "fr" or "en"). */
    public static void speak(Context ctx, String voiceName, float speed, String text, final Offline.Sink sink) throws TtsException {
        if (!installed(ctx)) throw new TtsException(TtsException.NO_VOICE, "eSpeak is not installed");
        if (!LIB) throw new TtsException(TtsException.SERVER, "eSpeak native library unavailable");
        try {
            warm(ctx);
            if (!ready) throw new TtsException(TtsException.SERVER, "eSpeak failed to start");
            speak(text, voiceName, speed, new RSink() {
                public boolean start(int rate) { sink.start(rate); return true; }
                public boolean write(short[] pcm) {
                    byte[] b = new byte[pcm.length * 2];
                    for (int i = 0; i < pcm.length; i++) {
                        b[2 * i] = (byte) pcm[i];
                        b[2 * i + 1] = (byte) (pcm[i] >> 8);
                    }
                    sink.write(b, 0, b.length);
                    return !sink.stopped();
                }
            });
        } catch (TtsException e) { throw e; }
        catch (Throwable t) { throw new TtsException(TtsException.SERVER, String.valueOf(t)); }
    }
}
