package com.aftts.tts;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OnnxValue;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import ai.onnxruntime.TensorInfo;
import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONObject;

/**
 * MMS Arabic (Meta) spoken through its published ONNX export (Xenova/mms-tts-ara, exported from
 * facebook/mms-tts-ara). The model is CC BY-NC 4.0: non-commercial use only, and the app labels it that way.
 * The export is a single VITS graph with character input, so no conversion happens on the phone.
 */
final class MmsTts {
    static final int RATE = 16000;
    static final long MODEL_BYTES = 38361836L;
    static final long VOCAB_BYTES = 460L;
    static final String MODEL_SHA = "1eb1c801089928586ccc0baacc527e842e0d19904cb761c9b2f3421e5bd8cab7";
    static final String VOCAB_SHA = "047c0c27fa0c9acebf14dac703a082ab11494d22ad8586c330deb33a65e998a8";
    static final String VERSION = "mms-ara-1";
    private static final String BASE =
            "https://huggingface.co/Xenova/mms-tts-ara/resolve/e9dd80f91dcc6fb96b590806bb15421ec6d381c4/";
    private static final String MODEL_FILE = "mms-arabic.onnx";
    private static final String VOCAB_FILE = "vocab.json";
    private static final int MAX_CHARS = 300;

    private static final Object LOCK = new Object();
    private static final Object SPEAK = new Object();
    private static OrtEnvironment runtime;
    private static OrtSession session;
    private static Map<Character, Long> vocab;

    private MmsTts() {}

    static File dir(Context c) { return new File(new File(c.getFilesDir(), "models"), "mms-ar"); }

    static boolean installed(Context c) {
        File d = dir(c);
        return new File(d, ".ok").isFile()
                && new File(d, MODEL_FILE).length() == MODEL_BYTES
                && new File(d, VOCAB_FILE).length() == VOCAB_BYTES;
    }

    static String version(Context c) {
        File f = new File(dir(c), ".ver");
        if (!f.isFile()) return "";
        try {
            byte[] raw = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            try {
                int count = 0, n;
                while (count < raw.length && (n = in.read(raw, count, raw.length - count)) > 0) count += n;
            } finally { in.close(); }
            return new String(raw, "UTF-8").trim();
        } catch (IOException e) { return ""; }
    }

    static void delete(Context c) {
        synchronized (LOCK) { closeSession(); rm(dir(c)); }
    }

    private static void rm(File f) {
        if (f.isDirectory()) { File[] k = f.listFiles(); if (k != null) for (File x : k) rm(x); }
        f.delete();
    }

    static void install(Context c, ModelStore.Progress pr, boolean[] cancel) throws IOException {
        File d = dir(c);
        File parent = d.getParentFile();
        if (parent != null) parent.mkdirs();
        File tmp = new File(parent, "mms-ar.part");
        rm(tmp);
        if (!tmp.mkdirs()) throw new IOException("Could not create the MMS folder");
        try {
            fetch(BASE + "onnx/model_quantized.onnx", new File(tmp, MODEL_FILE), MODEL_BYTES, MODEL_SHA, pr, 0,
                    MODEL_BYTES + VOCAB_BYTES, cancel);
            fetch(BASE + "vocab.json", new File(tmp, VOCAB_FILE), VOCAB_BYTES, VOCAB_SHA, pr, MODEL_BYTES,
                    MODEL_BYTES + VOCAB_BYTES, cancel);
            write(new File(tmp, ".ver"), VERSION);
            new File(tmp, ".ok").createNewFile();
            rm(d);
            if (!tmp.renameTo(d)) throw new IOException("Could not finish the MMS download");
        } catch (IOException e) {
            rm(tmp);
            throw e;
        }
    }

    private static void fetch(String url, File out, long bytes, String sha, ModelStore.Progress pr, long previous,
                              long total, boolean[] cancel) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(40000);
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
                    if (count > bytes) throw new IOException("MMS file is larger than published");
                    dig.update(buf, 0, n);
                    os.write(buf, 0, n);
                    pr.on("download", previous + count, total);
                }
            } finally { os.close(); in.close(); }
            if (count != bytes || !hex(dig.digest()).equalsIgnoreCase(sha))
                throw new IOException("MMS file did not match its published checksum");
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

    static void warm(Context c) {
        try {
            if (!installed(c)) return;
            synchronized (LOCK) { open(c); }
        } catch (Throwable ignore) {}
    }

    private static void closeSession() {
        if (session != null) {
            try { session.close(); } catch (Throwable ignore) {}
            session = null;
        }
        vocab = null;
    }

    private static void open(Context c) throws IOException {
        if (session != null && vocab != null) return;
        File d = dir(c);
        try {
            if (runtime == null) runtime = OrtEnvironment.getEnvironment();
            if (vocab == null) {
                JSONObject json;
                try {
                    json = new JSONObject(readText(new File(d, VOCAB_FILE)));
                } catch (org.json.JSONException e) {
                    throw new IOException("MMS vocabulary is not readable: " + e.getMessage());
                }
                Map<Character, Long> map = new LinkedHashMap<>();
                java.util.Iterator<String> keys = json.keys();
                while (keys.hasNext()) {
                    String k = keys.next();
                    if (k.length() == 1) map.put(k.charAt(0), json.optLong(k));
                }
                if (map.isEmpty()) throw new IOException("MMS vocabulary is empty");
                vocab = map;
            }
            if (session == null) {
                try (OrtSession.SessionOptions opt = new OrtSession.SessionOptions()) {
                    opt.setIntraOpNumThreads(Math.min(3, Math.max(1, Runtime.getRuntime().availableProcessors() / 2)));
                    opt.setInterOpNumThreads(1);
                    opt.addConfigEntry("session.intra_op.allow_spinning", "0");
                    session = runtime.createSession(new File(d, MODEL_FILE).getAbsolutePath(), opt);
                }
                Map<String, ai.onnxruntime.NodeInfo> inputs = session.getInputInfo();
                if (!inputs.containsKey("input_ids") || !inputs.containsKey("attention_mask"))
                    throw new IOException("Unsupported MMS model signature");
            }
        } catch (OrtException e) {
            closeSession();
            throw new IOException("MMS model did not load: " + e.getMessage());
        }
    }

    private static String readText(File f) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        InputStream in = new java.io.FileInputStream(f);
        try {
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) != -1) bos.write(b, 0, n);
        } finally { in.close(); }
        return new String(bos.toByteArray(), "UTF-8");
    }

    static void speak(Context c, Catalog.Voice v, float speed, String text, Offline.Sink sink) throws TtsException {
        if (!installed(c)) throw new TtsException(TtsException.NO_VOICE, "The MMS Arabic model is not installed");
        synchronized (SPEAK) {
            if (sink.stopped()) return;
            try {
                synchronized (LOCK) {
                    open(c);
                    boolean started = false;
                    float rate = Float.isFinite(speed) ? Math.max(0.5f, Math.min(5f, speed)) : 1f;
                    for (String part : chunks(text)) {
                        if (sink.stopped()) return;
                        short[] pcm = synthesize(part);
                        if (pcm.length == 0) continue;
                        if (!started) { sink.start(RATE); started = true; }
                        if (Math.abs(rate - 1f) > 0.03f) pcm = Dsp.stretch(pcm, rate);
                        byte[] bytes = Dsp.toBytes(pcm, 1f);
                        for (int at = 0; at < bytes.length && !sink.stopped(); at += 4096)
                            sink.write(bytes, at, Math.min(4096, bytes.length - at));
                    }
                }
            } catch (IOException e) {
                if (!sink.stopped()) throw new TtsException(TtsException.SERVER, "MMS: " + e.getMessage());
            } catch (OrtException e) {
                if (!sink.stopped()) throw new TtsException(TtsException.SERVER, "MMS: " + e.getMessage());
            } catch (LinkageError e) {
                if (!sink.stopped()) throw new TtsException(TtsException.SERVER, "MMS is not available on this device");
            }
        }
    }

    private static short[] synthesize(String text) throws OrtException, IOException {
        long[] ids = tokens(text);
        if (ids.length < 2) return new short[0];
        long[] mask = new long[ids.length];
        java.util.Arrays.fill(mask, 1L);
        try (OnnxTensor input = OnnxTensor.createTensor(runtime, new long[][]{ids});
             OnnxTensor attention = OnnxTensor.createTensor(runtime, new long[][]{mask})) {
            Map<String, OnnxTensor> feeds = new LinkedHashMap<>();
            feeds.put("input_ids", input);
            feeds.put("attention_mask", attention);
            try (OrtSession.Result result = session.run(feeds, java.util.Collections.singleton("waveform"))) {
                OnnxValue value = result.get("waveform").orElseThrow(() -> new IOException("MMS returned no audio"));
                if (!(value instanceof OnnxTensor)) throw new IOException("Invalid MMS output");
                OnnxTensor tensor = (OnnxTensor) value;
                TensorInfo info = tensor.getInfo();
                float[] flat = flatten(tensor.getValue(), info);
                short[] out = new short[flat.length];
                for (int i = 0; i < flat.length; i++) {
                    float f = flat[i];
                    if (f > 1f) f = 1f; else if (f < -1f) f = -1f;
                    out[i] = (short) Math.round(f * 32767f);
                }
                return out;
            }
        }
    }

    private static float[] flatten(Object value, TensorInfo info) throws IOException {
        int size = 1;
        for (long d : info.getShape()) size *= (int) Math.max(1, d);
        float[] out = new float[size];
        if (value instanceof float[][]) {
            float[][] rows = (float[][]) value;
            int at = 0;
            for (float[] row : rows) for (float f : row) if (at < size) out[at++] = f;
            return out;
        }
        if (value instanceof float[]) return (float[]) value;
        throw new IOException("Unexpected MMS audio format");
    }

    /**
     * The model's own tokenizer: characters it does not know are dropped, spaces are kept, and a blank token
     * (id 0, the same id as the letter alif) is interleaved between every two characters.
     */
    private static long[] tokens(String text) {
        if (vocab == null) return new long[0];
        Long space = vocab.get(' ');
        List<Long> ids = new ArrayList<>();
        String t = text == null ? "" : text.trim();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            Long id = vocab.get(ch);
            if (id == null && Character.isWhitespace(ch)) id = space;
            if (id != null) ids.add(id);
        }
        while (!ids.isEmpty() && space != null && ids.get(ids.size() - 1).equals(space)) ids.remove(ids.size() - 1);
        long[] out = new long[ids.size() * 2 + 1];
        out[0] = 0L;
        for (int i = 0; i < ids.size(); i++) {
            out[2 * i + 1] = ids.get(i);
            out[2 * i + 2] = 0L;
        }
        return out;
    }

    /** Long text is spoken sentence by sentence, so a stop request takes effect quickly. */
    private static List<String> chunks(String text) {
        List<String> out = new ArrayList<>();
        String t = text == null ? "" : text;
        int from = 0;
        while (from < t.length()) {
            int end = Math.min(t.length(), from + MAX_CHARS);
            if (end < t.length()) {
                int best = end;
                for (int i = end - 1; i > from + 80; i--) {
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
