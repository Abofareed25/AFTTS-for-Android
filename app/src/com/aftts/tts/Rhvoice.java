package com.aftts.tts;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/** Fasih voices: the RHVoice engine (with Fasih's WORLD vocoder patch) behind the offline-voice interface. */
public class Rhvoice {
    private interface RSink { boolean start(int rate); boolean write(short[] pcm); }

    // The engine is Fasih's own RHVoice build (org.pbt.fasih.TTSEngine, libRHVoice_jni.so from the Fasih app, GPL-3.0),
    // loaded by name so the classes can come straight from the Fasih dex that is packaged with the app.
    private static Object engine;
    private static java.util.List<String> engineNames = new java.util.ArrayList<String>();

    private static final class Quiet implements java.lang.reflect.InvocationHandler {
        public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
            Class<?> r = m.getReturnType();
            if (m.getName().equals("hashCode")) return System.identityHashCode(p);
            if (m.getName().equals("equals")) return p == a[0];
            if (m.getName().equals("toString")) return "q";
            return r == boolean.class ? (Object) Boolean.FALSE : r == int.class ? (Object) Integer.valueOf(0) : null;
        }
    }

    private static void closeEngine() {
        if (engine != null) { try { engine.getClass().getMethod("shutdown").invoke(engine); } catch (Throwable ignore) {} }
        engine = null; engineNames = new java.util.ArrayList<String>();
    }

    private static void init(Context engineContext,String dataPath, String configPath) throws Exception {
        closeEngine();
        File root = new File(dataPath);
        java.util.List<String> paths = new java.util.ArrayList<String>();
        File[] vs = new File(root, "voices").listFiles();
        if (vs != null) for (File d : vs) if (d.isDirectory() && new File(d, ".ok").exists() && new File(d, "voice.info").exists()) paths.add(d.getAbsolutePath());
        // Local import batches only become visible after their single atomic rename.
        VoiceImport.forInstalled(engineContext, d -> paths.add(d.getAbsolutePath()));
        File[] ls = new File(root, "languages").listFiles();
        if (ls != null) for (File d : ls) if (d.isDirectory()) paths.add(d.getAbsolutePath());
        File pk = new File(root, "packages"); pk.mkdirs();
        Class<?> tc = Class.forName("org.pbt.fasih.TTSEngine"), lc = Class.forName("org.pbt.fasih.Logger");
        Object logger = java.lang.reflect.Proxy.newProxyInstance(lc.getClassLoader(), new Class<?>[]{lc}, new Quiet());
        engine = tc.getConstructor(String.class, String.class, String[].class, String.class, lc).newInstance("", configPath, paths.toArray(new String[0]), pk.getAbsolutePath(), logger);
        java.util.List<?> vi = (java.util.List<?>) tc.getMethod("getVoices").invoke(engine);
        for (Object v : vi) engineNames.add((String) v.getClass().getMethod("getName").invoke(v));
    }

    private static String[] voices() { return engineNames.toArray(new String[0]); }

    private static String norm(String x) { return x == null ? "" : x.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", ""); }

    /** The name the engine knows a voice by (for example "Amani Premium" for the catalog id "Amani-Premium"). */
    private static String resolveName(String id) {
        for (String n : engineNames) if (n.equalsIgnoreCase(id)) return n;
        String k = norm(id);
        for (String n : engineNames) if (norm(n).equals(k)) return n;
        return null;
    }

    private static void speak(String text, String voice, double rate, final RSink sink) throws Exception {
        Class<?> pc = Class.forName("org.pbt.fasih.SynthesisParameters"), cc = Class.forName("org.pbt.fasih.TTSClient");
        Object sp = pc.getConstructor().newInstance();
        pc.getMethod("setVoiceProfile", String.class).invoke(sp, voice);
        pc.getMethod("setRate", double.class).invoke(sp, rate);
        Object client = java.lang.reflect.Proxy.newProxyInstance(cc.getClassLoader(), new Class<?>[]{cc}, new java.lang.reflect.InvocationHandler() {
            public Object invoke(Object p, java.lang.reflect.Method m, Object[] a) {
                if (m.getName().equals("setSampleRate")) return sink.start((Integer) a[0]);
                if (m.getName().equals("playSpeech")) return sink.write((short[]) a[0]);
                if (m.getName().equals("hashCode")) return System.identityHashCode(p);
                if (m.getName().equals("equals")) return p == a[0];
                return m.getName().equals("toString") ? "c" : null;
            }
        });
        try { engine.getClass().getMethod("speak", String.class, pc, cc).invoke(engine, text, sp, client); }
        catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e; }
    }

    private static boolean ready = false;
    public static synchronized void invalidate() { ready = false; closeEngine(); }

    public static File dataDir(Context c) { return new File(c.getFilesDir(), "rhvoice"); }

    /** Extract the bundled language data once. The bundle carries Fasih's own Arabic, Arabic_fasih and English
        packs (from the Fasih APK): Arabic_fasih is the language the Fasih voices declare in voice.info, and its
        rules (a much larger g2p.fst) are what make those voices pronounce correctly. */
    public static synchronized void ensure(Context c) throws IOException {
        File root = dataDir(c);
        File stamp = new File(root, ".lang-fasih-1.1");
        if (stamp.exists()) return;
        File langs = new File(root, "languages");
        String[] names = c.getAssets().list("rhvoice/languages");
        if (names != null) for (String n : names) {
            File dst = new File(langs, n);
            File tmp=new File(root,"lang-staging-"+n), bak=new File(root,"lang-backup-"+n);
            if(bak.exists()&&!dst.exists()&&!bak.renameTo(dst))throw new IOException("restore language: "+n);
            deleteTree(tmp); deleteTree(bak);
            copyAssets(c,"rhvoice/languages/"+n,tmp); langs.mkdirs();
            if(dst.exists()&&!dst.renameTo(bak))throw new IOException("stage language: "+n);
            if(!tmp.renameTo(dst)){if(bak.exists())bak.renameTo(dst);throw new IOException("install language: "+n);}
            deleteTree(bak);
        }
        new File(root, "config").mkdirs();
        stamp.createNewFile();
        ready = false;
    }

    private static void deleteTree(File f) {
        File[] k = f.listFiles();
        if (k != null) for (File x : k) deleteTree(x);
        f.delete();
    }

    private static void writeText(File f, String t) throws IOException {
        f.getParentFile().mkdirs();
        FileOutputStream os = new FileOutputStream(f);
        try { os.write(t.getBytes("UTF-8")); } finally { os.close(); }
    }

    // ---- Arabic input preparation ----
    // The Fasih Arabic rules read fully vowelled text; the engine silently drops every word it cannot read, so plain
    // (unvowelled) Arabic came out as silence. Words that carry no marks at all get approximate vowels here.
    private static boolean isMark(char c) { return (c >= 0x064B && c <= 0x0652) || c == 0x0670; }
    private static boolean isArLetter(char c) { return (c >= 0x0621 && c <= 0x063A) || (c >= 0x0641 && c <= 0x064A) || c == 0x0671 || c == 0x067E || c == 0x06A4 || c == 0x06AF || c == 0x0686; }

    static String vowelize(String text) {
        StringBuilder out = new StringBuilder();
        int n = text.length(), i = 0;
        while (i < n) {
            if (!isArLetter(text.charAt(i))) { out.append(text.charAt(i++)); continue; }
            int j = i;
            boolean marks = false;
            while (j < n && (isArLetter(text.charAt(j)) || isMark(text.charAt(j)))) { if (isMark(text.charAt(j))) marks = true; j++; }
            String w = text.substring(i, j);
            out.append(marks ? w : vowelWord(w));
            i = j;
        }
        return out.toString();
    }

    private static String vowelWord(String w) {
        w = w.replace("\u0640", "");
        int n = w.length();
        if (n == 1) return w;
        StringBuilder o = new StringBuilder();
        int start = 0;
        if (n >= 4 && w.charAt(0) == '\u0627' && w.charAt(1) == '\u0644') { o.append("\u0627\u0644\u0652"); start = 2; }
        boolean prevCons = false; // previous letter is a consonant that already got its vowel from this loop
        for (int k = start; k < n; k++) {
            char c = w.charAt(k);
            boolean last = k == n - 1;
            char nx = last ? 0 : w.charAt(k + 1);
            if (c == '\u0627' || c == '\u0649' || c == '\u0671') { o.append(c); prevCons = false; continue; }
            if ((c == '\u0648' || c == '\u064A') && prevCons && k > start) { o.append(c); prevCons = false; continue; } // long vowel
            o.append(c);
            if (c == '\u0629') { prevCons = false; continue; } // teh marbuta
            if (last) { o.append('\u0652'); prevCons = false; continue; }
            char v;
            if (nx == '\u0627') v = '\u064E';
            else if (nx == '\u0648' && k + 1 < n - 0) v = '\u064F';
            else if (nx == '\u064A') v = '\u0650';
            else if (c == '\u0625') v = '\u0650';
            else v = '\u064E';
            o.append(v);
            prevCons = true;
        }
        return o.toString();
    }

    /** Fasih voices are recorded quietly; raise the level and round off peaks instead of clipping them. */
    private static short boost(short s) {
        float x = s / 32768f * 2.2f;
        float a = Math.abs(x);
        if (a > 0.7f) a = 0.7f + 0.3f * (float) Math.tanh((a - 0.7f) / 0.3f);
        a = Math.min(a, 0.98f);
        return (short) Math.round((x < 0 ? -a : a) * 32767f);
    }

    private static void copyAssets(Context c, String path, File out) throws IOException {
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

    /** Warm start: unpack language data and start the engine so the first sentence of either language does not wait. */
    public static synchronized void warm(Context ctx) {
        try {
            ensure(ctx);
            File root = dataDir(ctx);
            if (!ready) { init(ctx,root.getAbsolutePath(), new File(root, "config").getAbsolutePath()); ready = true; }
        } catch (Throwable ignore) {}
    }

    public static void speak(Context ctx, String engineName, String lang, float speed, String text, final Offline.Sink sink) throws TtsException {
        // diacritize outside the engine lock so it can overlap with speech from another engine
        // Keyboard (character) echo: a single Arabic letter is unvowellable for the diacritizers and the
        // Fasih rules read the bare letter as a split-second grunt or drop it, so an Arabic voice says its
        // name instead (and names a Latin letter in Arabic, which the Arabic voice can read). A non-Arabic
        // voice reads a Latin letter natively; feeding it the Arabic name instead came out as silence.
        String letter = null;
        if (Synth.langOf(lang).equals("ar")) {
            letter = Fdict.echo(ctx, text); // Fasih's character/diacritic names (covers marked hamza forms, bare harakat, symbols)
            if (letter == null) letter = Letters.expandSingle(text);
        }
        String prepared = letter != null ? letter : Synth.langOf(lang).equals("ar") ? Diacritizer.prepareArabic(ctx,text) : Diacritizer.prepare(ctx,text);
        speakPrepared(ctx, engineName, speed, prepared, sink);
    }

    private static synchronized void speakPrepared(Context ctx, String engineName, float speed, String text, final Offline.Sink sink) throws TtsException {
        try {
            ensure(ctx);
            File root = dataDir(ctx);
            if (!ready) {
                init(ctx,root.getAbsolutePath(), new File(root, "config").getAbsolutePath());
                ready = true;
            }
            String prof = resolveName(engineName);
            if (prof == null) {
                init(ctx,root.getAbsolutePath(), new File(root, "config").getAbsolutePath()); // pick up newly downloaded voices
                prof = resolveName(engineName);
                if (prof == null) throw new TtsException(TtsException.NO_VOICE, engineName);
            }
            final boolean premium = engineName.toLowerCase(java.util.Locale.ROOT).contains("premium");
            speak(text, prof, speed, new RSink() {
                public boolean start(int rate) { sink.start(rate); return true; }
                public boolean write(short[] pcm) {
                    byte[] b = new byte[pcm.length * 2];
                    for (int i = 0; i < pcm.length; i++) {
                        short v = premium ? pcm[i] : boost(pcm[i]);
                        b[2 * i] = (byte) v;
                        b[2 * i + 1] = (byte) (v >> 8);
                    }
                    sink.write(b, 0, b.length);
                    return !sink.stopped();
                }
            });
        } catch (TtsException e) { throw e; }
        catch (Throwable t) { throw new TtsException(TtsException.SERVER, String.valueOf(t)); }
    }
}
