package com.aftts.tts;

import android.content.Context;
import java.io.File;

/** Fasih "consonant repair" for the Arabic world voices: applies or removes the repair patch on a voice's data
    with Fasih's own routine (org.pbt.fasih.FasihQualityHelper). Off by default, as in Fasih. */
public final class Repair {
    public static final String KEY = "consonant_repair";
    private Repair() {}

    public static boolean on(Context c) { return Prefs.get(c).getBoolean(KEY, false); }

    public static void applyIfOn(Context c) { if (on(c)) apply(c, true); }

    /** Runs in the calling thread; call it off the UI thread. */
    public static synchronized void apply(Context c, boolean wanted) {
        try {
            Rhvoice.invalidate();
            File[] vs = new File(Rhvoice.dataDir(c), "voices").listFiles();
            if (vs == null) return;
            Class<?> qc = Class.forName("org.pbt.fasih.FasihQualityHelper$QualityState");
            Class<?> hc = Class.forName("org.pbt.fasih.FasihQualityHelper");
            Object st = qc.getConstructor(int.class, String.class, boolean.class, boolean.class).newInstance(50, "b0", wanted, true);
            java.lang.reflect.Method m = hc.getDeclaredMethod("applyToVoice", Context.class, File.class, qc, boolean.class);
            m.setAccessible(true);
            for (File d : vs) {
                if (!d.isDirectory() || !new File(d, ".ok").exists() || !new File(d, "variants/base.data").isFile()) continue;
                File rp = new File(d, "variants/repair.patch");
                if (!rp.isFile()) copyAsset(c, name(d), rp);
                try { m.invoke(null, c, d, st, Boolean.TRUE); } catch (Throwable ignore) {}
            }
        } catch (Throwable ignore) {
        } finally { Rhvoice.invalidate(); }
    }

    private static String name(File d) {
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(new File(d, "voice.info")))) {
            String l; while ((l = r.readLine()) != null) if (l.startsWith("name=")) return l.substring(5).trim();
        } catch (Exception ignore) {}
        return d.getName();
    }

    private static void copyAsset(Context c, String name, File out) {
        try (java.io.InputStream in = c.getAssets().open("patches/Arabic/" + name + "/repair.patch"); java.io.FileOutputStream os = new java.io.FileOutputStream(out)) {
            byte[] b = new byte[8192]; int n; while ((n = in.read(b)) > 0) os.write(b, 0, n);
        } catch (Exception ignore) { out.delete(); }
    }
}
