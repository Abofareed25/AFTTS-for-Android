package com.aftts.tts;

import android.content.Context;
import android.media.MediaPlayer;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Loads and plays a voice's published sample, or synthesizes a short greeting with an installed
 * offline voice. Shared by the voice list and the single-voice page so both behave the same.
 */
final class SamplePlayer {
    interface Host {
        void onSampleState(String voiceId);   // the playing voice changed (may be null)
        void onSampleMessage(String text);    // short status line, also announced
        void onSampleBroken(String voiceId);  // this voice cannot play a sample here; drop its button
    }

    private static volatile String busy;
    private static MediaPlayer player;
    private static File file;

    private SamplePlayer() {}

    static boolean isBusy(String id) { return id != null && id.equals(busy); }
    static String busyId() { return busy; }

    /** A published sample, or a synthesized greeting for the engines that ship their own voices. */
    static boolean hasSample(Catalog.Voice v) {
        return v != null && (v.sample != null || synthesizes(v));
    }

    /**
     * Whether the button belongs on this voice at all: a published sample, or a greeting the engine
     * itself can say once the voice is installed. Nothing else gets a button, and a voice that failed
     * once keeps its button: a failure is usually the network, not the voice.
     */
    static boolean canPlay(Context c, Catalog.Voice v) {
        if (v == null) return false;
        if (v.sample != null) return true;
        return synthesizes(v) && ModelStore.installed(c, v.id);
    }

    /** Every offline voice in the app can say a greeting once it is installed. */
    private static boolean synthesizes(Catalog.Voice v) {
        return v.type == Catalog.TINYVOCA || v.type == Catalog.RHVOICE || v.type == Catalog.PHONON
                || v.type == Catalog.CADENCE || v.type == Catalog.MMSAR || v.type == Catalog.SUPERT
                || v.type == Catalog.POCKET || v.type == Catalog.KOKORO || v.type == Catalog.KITTEN
                || v.type == Catalog.VITS || v.type == Catalog.MATCHA || v.type == Catalog.FNEURAL
                || v.type == Catalog.ESPEAK;
    }

    static void stop() {
        busy = null;
        TinyVoca.cancelStopped();
        if (player != null) {
            try { player.stop(); } catch (Throwable ignore) {}
            try { player.release(); } catch (Throwable ignore) {}
            player = null;
        }
        if (file != null) { file.delete(); file = null; }
    }

    /** Play this voice, or stop it if it is the one playing. */
    static void toggle(final Context app, final Catalog.Voice v, final Host host) {
        if (v == null) return;
        if (isBusy(v.id)) {
            stop();
            host.onSampleState(null);
            host.onSampleMessage(app.getString(R.string.sample_stopped));
            return;
        }
        boolean installed = ModelStore.installed(app, v.id);
        if (v.sample == null) {
            if (installed && synthesizes(v)) synth(app, v, host);
            else { host.onSampleBroken(v.id); host.onSampleMessage(app.getString(R.string.no_sample)); }
            return;
        }
        if (installed && synthesizes(v)) { synth(app, v, host); return; }
        stop();
        busy = v.id;
        host.onSampleState(v.id);
        host.onSampleMessage(app.getString(R.string.sample_loading));
        new Thread(() -> {
            File f = null;
            try {
                f = File.createTempFile("sample_", ".audio", app.getCacheDir());
                if (v.sample.startsWith("asset:")) {
                    InputStream ai = app.getAssets().open(v.sample.substring(6));
                    FileOutputStream ao = new FileOutputStream(f);
                    byte[] ab = new byte[16384];
                    int an;
                    while ((an = ai.read(ab)) != -1) ao.write(ab, 0, an);
                    ao.close();
                    ai.close();
                    final File adone = f;
                    main(app, () -> {
                        if (!isBusy(v.id)) { adone.delete(); return; }
                        play(app, v, adone, host);
                    });
                    return;
                }
                HttpURLConnection c = (HttpURLConnection) new URL(v.sample).openConnection();
                c.setConnectTimeout(15000);
                c.setReadTimeout(20000);
                c.setInstanceFollowRedirects(true);
                if (c.getResponseCode() != 200) throw new java.io.IOException("HTTP " + c.getResponseCode());
                InputStream in = c.getInputStream();
                FileOutputStream os = new FileOutputStream(f);
                try {
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) != -1) os.write(buf, 0, n);
                } finally { os.close(); in.close(); c.disconnect(); }
                final File done = f;
                main(app, () -> {
                    if (!isBusy(v.id)) { done.delete(); return; }
                    play(app, v, done, host);
                });
            } catch (Throwable t) {
                if (f != null) f.delete();
                main(app, () -> {
                    if (isBusy(v.id)) {
                        busy = null;
                        host.onSampleState(null);
                        host.onSampleBroken(v.id);
                        host.onSampleMessage(app.getString(R.string.sample_failed));
                    }
                });
            }
        }).start();
    }

    /** Voices with no published sample: say a short greeting with the installed voice. */
    private static void synth(final Context app, final Catalog.Voice v, final Host host) {
        stop();
        busy = v.id;
        host.onSampleState(v.id);
        host.onSampleMessage(app.getString(R.string.sample_loading));
        new Thread(() -> {
            File f = null;
            try {
                final java.io.ByteArrayOutputStream pcm = new java.io.ByteArrayOutputStream();
                final int[] rate = {24000};
                String txt = v.lang.equals("ar")
                        ? "\u0627\u0644\u0633\u0644\u0627\u0645 \u0639\u0644\u064a\u0643\u0645. \u0647\u0630\u0627 \u0645\u062b\u0627\u0644 \u0639\u0644\u0649 \u0635\u0648\u062a\u064a."
                        : "Hello. This is a sample of my voice.";
                Offline.speak(app, v.id, 0, 1f, txt, new Offline.Sink() {
                    public void start(int r) { rate[0] = r; }
                    public void write(byte[] b, int o, int l) { pcm.write(b, o, l); }
                    public boolean stopped() { return !isBusy(v.id); }
                });
                if (!isBusy(v.id)) return;
                if (pcm.size() == 0) throw new java.io.IOException("No audio");
                f = File.createTempFile("sample_", ".wav", app.getCacheDir());
                writeWav(f, pcm.toByteArray(), rate[0]);
                final File done = f;
                main(app, () -> {
                    if (isBusy(v.id)) play(app, v, done, host);
                    else done.delete();
                });
            } catch (Throwable t) {
                if (f != null) f.delete();
                main(app, () -> {
                    if (isBusy(v.id)) {
                        busy = null;
                        host.onSampleState(null);
                        host.onSampleBroken(v.id);
                        host.onSampleMessage(app.getString(R.string.sample_failed));
                    }
                });
            }
        }).start();
    }

    private static void play(final Context app, final Catalog.Voice v, final File f, final Host host) {
        try {
            file = f;
            player = new MediaPlayer();
            player.setDataSource(f.getAbsolutePath());
            player.setOnCompletionListener(mp -> {
                stop();
                host.onSampleState(null);
                host.onSampleMessage(app.getString(R.string.sample_stopped));
            });
            player.setOnErrorListener((mp, what, extra) -> {
                stop();
                host.onSampleState(null);
                host.onSampleMessage(app.getString(R.string.sample_failed));
                return true;
            });
            player.prepare();
            player.start();
            host.onSampleMessage(app.getString(R.string.playing));
        } catch (Throwable t) {
            stop();
            host.onSampleState(null);
            host.onSampleBroken(v.id);
            host.onSampleMessage(app.getString(R.string.sample_failed));
        }
    }

    private static void main(Context c, Runnable r) {
        new android.os.Handler(c.getMainLooper()).post(r);
    }

    static void writeWav(File f, byte[] pcm, int rate) throws java.io.IOException {
        java.io.DataOutputStream d = new java.io.DataOutputStream(new FileOutputStream(f));
        d.writeBytes("RIFF");
        d.writeInt(Integer.reverseBytes(36 + pcm.length));
        d.writeBytes("WAVEfmt ");
        d.writeInt(Integer.reverseBytes(16));
        d.writeShort(Short.reverseBytes((short) 1));
        d.writeShort(Short.reverseBytes((short) 1));
        d.writeInt(Integer.reverseBytes(rate));
        d.writeInt(Integer.reverseBytes(rate * 2));
        d.writeShort(Short.reverseBytes((short) 2));
        d.writeShort(Short.reverseBytes((short) 16));
        d.writeBytes("data");
        d.writeInt(Integer.reverseBytes(pcm.length));
        d.write(pcm);
        d.close();
    }
}
