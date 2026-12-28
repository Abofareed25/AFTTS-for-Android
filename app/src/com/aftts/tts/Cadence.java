package com.aftts.tts;

import android.content.Context;
import com.cadence.pulse.AudioStreamCallback;
import com.cadence.pulse.CadenceEngine;
import com.cadence.pulse.VoiceInfo;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;

/**
 * Cadence (Jumping Fridge) voices, through the published Cadence Pulse SDK.
 * The library and the voice models are redistributed unmodified under the Cadence Pulse licence, which allows
 * embedding them in an application that carries the licence text and attribution: assets/licenses/Cadence-Pulse-LICENSE.txt.
 */
final class Cadence {
    static final String VERSION = "7.2";
    private static final String BASE =
            "https://raw.githubusercontent.com/notex29/cadence-pulse-android-sdk/3157f2357d59c1294d6b2da51b58b2a7c22d5a33/voices/";

    static final class Part {
        final String path, sha;
        final long bytes;
        Part(String path, long bytes, String sha) { this.path = path; this.bytes = bytes; this.sha = sha; }
        String name() { return path.substring(path.lastIndexOf('/') + 1); }
    }

    static final Part[] AR = {
            new Part("ar/cadence_hnm_ar.bin", 146040L, "686f249b7b1abb9b7df432f745d4ea11b1613eb0cdb04696a569444c487df744")
    };
    static final Part[] EN = {
            new Part("en/cadence_hnm.bin", 282572L, "6e8327093b5bb6592bbdd58cb3a0b73ef6d6141da58e4dbb7200acd354f360fe"),
            new Part("en/cadence_hnm_dict.bin", 2473727L, "d8e723c1c003c86b0ac4717b2d0b6c444a6b9c2bdb996fd128ad7dd2f556e6ca")
    };

    /** Voice id, the name the library gives it, and its measured speed against the other voices at one setting. */
    private static final String[][] VOICES = {
            {"cadence-ar-tariq", "Tariq", "ar", "1.325", "0"},
            {"cadence-ar-layla", "Layla", "ar", "1.293", "1"},
            {"cadence-en-daniel", "Daniel", "en", "0.881", "0"},
            {"cadence-en-claire", "Claire", "en", "0.795", "1"},
            {"cadence-en-daniel-legacy", "Daniel Legacy", "en", "0.881", "2"},
            {"cadence-en-claire-legacy", "Claire Legacy", "en", "0.795", "3"}
    };

    private static final Object LOCK = new Object();
    private static final Object SPEAK = new Object();
    private static Boolean supported;
    private static CadenceEngine engine;
    private static String loadedLang;

    private Cadence() {}

    static Part[] parts(String lang) { return "ar".equals(lang) ? AR : EN; }

    static String langOf(String voiceId) {
        if (voiceId == null || !voiceId.startsWith("cadence-")) return null;
        String rest = voiceId.substring("cadence-".length());
        int dash = rest.indexOf('-');
        String lang = dash < 0 ? rest : rest.substring(0, dash);
        return "ar".equals(lang) || "en".equals(lang) ? lang : null;
    }

    static String nameOf(String voiceId) {
        for (String[] row : VOICES) if (row[0].equals(voiceId)) return row[1];
        return null;
    }

    /** The voice's number inside its language in the library, used when its name is not what we expect. */
    static int indexOf(String voiceId) {
        for (String[] row : VOICES) if (row[0].equals(voiceId)) {
            try { return Integer.parseInt(row[4]); } catch (NumberFormatException e) { return -1; }
        }
        return -1;
    }

    static float speedOf(String voiceId) {
        for (String[] row : VOICES) if (row[0].equals(voiceId)) {
            try { return Float.parseFloat(row[3]); } catch (NumberFormatException e) { return 1f; }
        }
        return 1f;
    }

    static long bytesOf(String lang) {
        long total = 0;
        for (Part p : parts(lang)) total += p.bytes;
        return total;
    }

    static File dir(Context c, String lang) { return new File(new File(c.getFilesDir(), "cadence"), lang); }

    /** Each voice keeps its own copy of the model, so every voice downloads and deletes on its own. */
    static File voiceDir(Context c, String voiceId) { return new File(new File(c.getFilesDir(), "cadence"), voiceId); }

    private static String langFor(String key) {
        if (key == null) return null;
        return key.startsWith("cadence-") ? langOf(key) : key;
    }

    /** True when the device can load the library (Android 7 and later, with the matching ABI). */
    static boolean supported() {
        synchronized (LOCK) {
            if (supported == null) {
                boolean ok = false;
                try {
                    System.loadLibrary("cadence_pulse");
                    ok = android.os.Build.VERSION.SDK_INT >= 24;
                } catch (Throwable t) {
                    android.util.Log.w("AFTTS", "Cadence library did not load", t);
                }
                supported = ok;
            }
            return supported;
        }
    }

    static boolean installed(Context c, String key) {
        String lang = langFor(key);
        if (lang == null) return false;
        File d = voiceDir(c, key);
        if (!new File(d, ".ok").isFile()) return false;
        for (Part p : parts(lang)) if (new File(d, p.name()).length() != p.bytes) return false;
        return true;
    }

    static String version(Context c, String key) {
        File f = new File(voiceDir(c, key), ".ver");
        if (!f.isFile()) return "";
        try {
            byte[] raw = new byte[(int) f.length()];
            FileInputStream in = new FileInputStream(f);
            try {
                int count = 0, n;
                while (count < raw.length && (n = in.read(raw, count, raw.length - count)) > 0) count += n;
            } finally { in.close(); }
            return new String(raw, "UTF-8").trim();
        } catch (IOException e) { return ""; }
    }

    static void delete(Context c, String key) {
        if (key == null) return;
        synchronized (LOCK) {
            closeEngine();
            rm(voiceDir(c, key));
        }
    }

    private static void rm(File f) {
        if (f.isDirectory()) { File[] k = f.listFiles(); if (k != null) for (File x : k) rm(x); }
        f.delete();
    }

    static void install(Context c, String key, ModelStore.Progress pr, boolean[] cancel) throws IOException {
        String lang = langFor(key);
        if (lang == null) throw new IOException("Cadence package is unknown");
        Part[] pack = parts(lang);
        File d = voiceDir(c, key);
        File parent = d.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(parent, key + ".part");
        rm(tmp);
        if (!tmp.mkdirs()) throw new IOException("Could not create the Cadence folder");
        long total = bytesOf(lang), done = 0;
        try {
            for (Part p : pack) {
                if (cancel[0]) throw new IOException("cancelled");
                File out = new File(tmp, p.name());
                fetch(BASE + p.path, out, p, pr, done, total, cancel);
                done += p.bytes;
                pr.on("download", done, total);
            }
            write(new File(tmp, ".ver"), VERSION);
            new File(tmp, ".ok").createNewFile();
            rm(d);
            if (!tmp.renameTo(d)) throw new IOException("Could not finish the Cadence package");
        } catch (IOException e) {
            rm(tmp);
            throw e;
        }
    }

    private static void fetch(String url, File out, Part part, ModelStore.Progress pr, long previous, long total,
                              boolean[] cancel) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "AF-TTS");
        try {
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            MessageDigest dig = MessageDigest.getInstance("SHA-256");
            InputStream in = c.getInputStream();
            FileOutputStream os = new FileOutputStream(out);
            long count = 0;
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) {
                    if (cancel[0]) throw new IOException("cancelled");
                    count += n;
                    if (count > part.bytes) throw new IOException("Cadence file is larger than published");
                    dig.update(buf, 0, n);
                    os.write(buf, 0, n);
                    pr.on("download", previous + count, total);
                }
            } finally { os.close(); in.close(); }
            if (count != part.bytes || !hex(dig.digest()).equalsIgnoreCase(part.sha))
                throw new IOException("Cadence file did not match the publisher's checksum");
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 is unavailable");
        } finally { c.disconnect(); }
    }

    private static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) s.append(String.format(Locale.ROOT, "%02x", b & 255));
        return s.toString();
    }

    private static void write(File f, String text) throws IOException {
        FileOutputStream os = new FileOutputStream(f);
        try { os.write(text.getBytes("UTF-8")); os.getFD().sync(); } finally { os.close(); }
    }

    static void warm(Context c, String voiceId) {
        try {
            String lang = langOf(voiceId);
            if (lang == null || !installed(c, voiceId)) return;
            synchronized (LOCK) { engineFor(c, voiceId); }
        } catch (Throwable ignore) {}
    }

    static void closeEngine() {
        if (engine != null) {
            try { engine.close(); } catch (Throwable ignore) {}
            engine = null;
            loadedLang = null;
        }
    }

    private static CadenceEngine engineFor(Context c, String voiceId) throws IOException {
        String lang = langOf(voiceId);
        if (lang == null) throw new IOException("Cadence voice is unknown");
        if (engine != null && !lang.equals(loadedLang)) { closeEngine(); }
        if (engine == null) {
            if (!supported()) throw new IOException("Cadence is not available on this device");
            CadenceEngine e = new CadenceEngine();
            e.setArabicPrePostProcessingEnabled(false);
            engine = e;
        }
        if (!lang.equals(loadedLang)) {
            File d = voiceDir(c, voiceId);
            if ("ar".equals(lang)) engine.loadArabicFromFile(new File(d, "cadence_hnm_ar.bin"));
            else engine.loadEnglishFromFiles(new File(d, "cadence_hnm.bin"), new File(d, "cadence_hnm_dict.bin"));
            loadedLang = lang;
        }
        return engine;
    }

    private static VoiceInfo pick(CadenceEngine e, String lang, String wanted, int index) {
        List<VoiceInfo> list = e.getVoices("ar".equals(lang) ? CadenceEngine.LANG_AR : CadenceEngine.LANG_EN);
        if (list == null || list.isEmpty()) return null;
        if (wanted != null) {
            String want = wanted.toLowerCase(Locale.ROOT);
            for (VoiceInfo v : list) {
                String n = v.getName();
                if (n != null && (n.toLowerCase(Locale.ROOT).equals(want) || n.toLowerCase(Locale.ROOT).startsWith(want)))
                    return v;
            }
        }
        if (index >= 0 && index < list.size()) return list.get(index);
        return null;
    }

    static void speak(Context c, Catalog.Voice v, float speed, String text, Offline.Sink sink) throws TtsException {
        String lang = langOf(v.id);
        if (lang == null) throw new TtsException(TtsException.NO_VOICE, "Cadence voice is unknown");
        if (!installed(c, v.id)) throw new TtsException(TtsException.NO_VOICE, "The Cadence package is not installed");
        synchronized (SPEAK) {
            if (sink.stopped()) return;
            try {
                synchronized (LOCK) {
                    CadenceEngine e = engineFor(c, v.id);
                    VoiceInfo voice = pick(e, lang, nameOf(v.id), indexOf(v.id));
                    if (voice == null) throw new IOException("The Cadence voice is missing from the library");
                    if (!e.setVoice(voice)) throw new IOException("The Cadence library refused the voice");
                    float rate = Float.isFinite(speed) ? speed : 1f;
                    rate = Math.max(0.5f, Math.min(5f, rate)) * speedOf(v.id);
                    e.setRate(Math.max(0.25f, Math.min(3f, rate)));
                    e.setPitch(1f);
                    e.setVolume(1f);
                    boolean started = false;
                    for (String part : chunks(text)) {
                        if (sink.stopped()) { e.cancel(); return; }
                        if (!started) { sink.start(e.getSampleRate()); started = true; }
                        int code = e.synthesizeStream(part, new AudioStreamCallback() {
                            @Override public boolean onAudioChunk(short[] pcm, int length) {
                                if (sink.stopped()) return false;
                                if (pcm == null || length < 1) return true;
                                byte[] bytes = new byte[length * 2];
                                for (int i = 0; i < length; i++) {
                                    int s = pcm[i];
                                    bytes[2 * i] = (byte) s;
                                    bytes[2 * i + 1] = (byte) (s >> 8);
                                }
                                sink.write(bytes, 0, bytes.length);
                                return !sink.stopped();
                            }
                        });
                        if (code != 0) throw new IOException("The Cadence library returned " + code);
                    }
                }
            } catch (IOException e) {
                if (!sink.stopped()) throw new TtsException(TtsException.SERVER, "Cadence: " + e.getMessage());
            } catch (LinkageError e) {
                if (!sink.stopped()) throw new TtsException(TtsException.SERVER, "Cadence is not available on this device");
            }
        }
    }

    /** Long text is spoken in sentence-sized pieces, so a stop request takes effect quickly. */
    private static java.util.List<String> chunks(String text) {
        java.util.List<String> out = new java.util.ArrayList<>();
        String t = text == null ? "" : text;
        int from = 0;
        while (from < t.length()) {
            int end = Math.min(t.length(), from + 400);
            if (end < t.length()) {
                int best = end;
                for (int i = end - 1; i > from + 100; i--) {
                    char ch = t.charAt(i);
                    if (".?!؟؛،\n".indexOf(ch) >= 0) { best = i + 1; break; }
                }
                end = best;
            }
            String part = t.substring(from, end).trim();
            if (!part.isEmpty()) out.add(part);
            from = end;
        }
        if (out.isEmpty()) out.add("");
        return out;
    }
}
