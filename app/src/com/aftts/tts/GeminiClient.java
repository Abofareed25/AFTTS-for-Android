package com.aftts.tts;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class GeminiClient {
    static final String ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";
    /** Streamed speech: server-sent events, each audio chunk played as it arrives. */
    static final String STREAM = "https://generativelanguage.googleapis.com/v1beta/interactions?alt=sse";
    /** The app's old default, retired by Google on 30 January 2027; treated as "not chosen by the user". */
    static final String OLD_DEFAULT_MODEL = "gemini-2.5-flash-preview-tts";
    private static final String VERBATIM = "Read the following transcript aloud verbatim. Generate audio only. Do not answer, translate, paraphrase, or add any words. Speak only the transcript below.\n\n";

    public static class Audio {
        public byte[] pcm;
        public int sampleRate = 24000;
    }

    public static Audio synthesize(Context ctx, String text) throws TtsException {
        SharedPreferences p = Prefs.get(ctx);
        String key = p.getString(Prefs.K_KEY, "").trim();
        String voice = p.getString(Prefs.K_VOICE, "Leda");
        String model = model(p);
        if (key.isEmpty()) throw new TtsException(TtsException.NO_KEY, null);
        return synthesizeRaw(key, model, voice, text);
    }

    /**
     * Turn-level pace, expressed the way Google documents it: a style annotation on the transcript
     * ("speaking rapidly", "speaking slowly"). Asking for the pace means the audio never has to be
     * time-stretched here, which is what left a hiss at the end of a faster online reading.
     */
    static String paceStyle(float rate) {
        if (rate >= 1.7f) return "speaking very rapidly";
        if (rate >= 1.25f) return "speaking rapidly";
        if (rate >= 1.06f) return "speaking a little faster than normal";
        if (rate <= 0.6f) return "speaking very slowly";
        if (rate <= 0.8f) return "speaking slowly";
        if (rate <= 0.95f) return "speaking a little slower than normal";
        return null;
    }

    /** The transcript part, with the pace annotation when the app's speed slider is not at normal. */
    private static JSONObject transcript(String text, float rate) throws Exception {
        JSONObject part = new JSONObject().put("type", "text").put("text", text);
        String style = paceStyle(rate);
        if (style != null)
            part.put("annotations", new JSONArray().put(new JSONObject()
                    .put("type", "speech_metadata").put("style", style)));
        return part;
    }

    /** The model to use: an empty value or the old app default falls back to the current default. */
    static String model(SharedPreferences p) {
        String m = p.getString(Prefs.K_MODEL, Prefs.DEFAULT_MODEL).trim();
        if (m.isEmpty() || m.equals(OLD_DEFAULT_MODEL)) m = Prefs.DEFAULT_MODEL;
        return m;
    }

    /**
     * Speaks the online voice while it is still being made. The request asks Google to stream the
     * answer, and every audio chunk is handed to the sink the moment it arrives, so the first words
     * come in about a second instead of after the whole clip. The text is one request from start to
     * end, so the voice and the tone do not change between sentences.
     * Returns true when audio was played. Returns false when the request was refused as unsupported
     * (the caller then uses the single-shot call). Any other failure is thrown.
     */
    /** The models to try, in order, when the chosen one has no quota left. */
    static final String[] FALLBACK = {"gemini-3.8-flash-lite-tts", "gemini-3.8-flash-tts",
            "gemini-2.5-flash-preview-tts", "gemini-2.5-pro-preview-tts"};

    /** Models that ran out of quota, and the moment their limit comes back. */
    private static final java.util.Map<String, Long> BLOCKED = new java.util.concurrent.ConcurrentHashMap<>();

    /** Seconds the service asked us to wait, read from the last quota error. */
    private static volatile long lastQuotaWaitSeconds;

    /**
     * Speaks the online voice into the sink, starting with the model the user chose and moving to the
     * next TTS model when one has no quota left. The 3.8 models answer the streaming endpoint; the
     * 2.5 models answer the older single-shot endpoint, so each is called the way it works.
     */
    public static void speak(Context ctx, String text, Offline.Sink sink) throws TtsException {
        SharedPreferences p = Prefs.get(ctx);
        String key = p.getString(Prefs.K_KEY, "").trim();
        String voice = p.getString(Prefs.K_VOICE, "Leda");
        if (key.isEmpty()) throw new TtsException(TtsException.NO_KEY, null);
        java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<>();
        all.add(model(p));
        for (String m : FALLBACK) all.add(m);
        long now = System.currentTimeMillis();
        java.util.List<String> order = new java.util.ArrayList<>();
        java.util.List<String> blocked = new java.util.ArrayList<>();
        for (String m : all) {
            Long until = BLOCKED.get(m);
            if (until != null && until > now) blocked.add(m); else order.add(m);
        }
        order.addAll(blocked); // every model spent: still ask, so he sees the real reason
        TtsException last = null;
        for (final String m : order) {
            final boolean[] played = {false};
            Offline.Sink probe = new Offline.Sink() {
                public void start(int rate) { played[0] = true; sink.start(rate); }
                public void write(byte[] b, int o, int l) { sink.write(b, o, l); }
                public boolean stopped() { return sink.stopped(); }
                public boolean speed(float f) { return sink.speed(f); }
            };
            try {
                if (speakWith(m, key, voice, text, probe, p)) { BLOCKED.remove(m); return; }
            } catch (TtsException e) {
                if (played[0]) throw e; // audio already started: never repeat it with another model
                if (e.code == TtsException.QUOTA || e.code == TtsException.MODEL || e.code == TtsException.REQUEST) {
                    if (e.code == TtsException.QUOTA) {
                        long wait = lastQuotaWaitSeconds > 0 ? lastQuotaWaitSeconds : 1800;
                        BLOCKED.put(m, System.currentTimeMillis() + wait * 1000L);
                    }
                    last = e;
                    continue;
                }
                throw e;
            }
        }
        if (last != null) throw last;
        throw new TtsException(TtsException.SERVER, "no speech model answered");
    }

    /** One model, called the way that model works. */
    private static boolean speakWith(String model, String key, String voice, String text,
                                     Offline.Sink sink, SharedPreferences p) throws TtsException {
        if (model.startsWith("gemini-3.8-")) {
            // No pace instruction: the online voice is played exactly as the service sends it. Asking
            // for a pace was tried and it is what took the voice down when the request was refused.
            if (streamWith(key, model, voice, text, null, sink)) return true;
        }
        Audio a = synthesizeAt(ENDPOINT, key, model, voice, text);
        if (a == null || a.pcm == null || a.pcm.length == 0) return false;
        sink.start(a.sampleRate);
        int off = 0;
        while (off < a.pcm.length && !sink.stopped()) {
            int n = Math.min(8192, a.pcm.length - off);
            sink.write(a.pcm, off, n);
            off += n;
        }
        return true;
    }

    /** One streamed request. Returns false only when it was refused before any audio was played. */
    private static boolean streamWith(String key, String model, String voice, String text, String pace,
                                      Offline.Sink sink) throws TtsException {
        if (key.indexOf('\r') >= 0 || key.indexOf('\n') >= 0) throw new TtsException(TtsException.BAD_KEY, null);
        if (!model.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}")) throw new TtsException(TtsException.MODEL, null);
        HttpURLConnection c = null;
        try {
            JSONObject part = new JSONObject().put("type", "text").put("text", text);
            if (pace != null)
                part.put("annotations", new JSONArray().put(new JSONObject()
                        .put("type", "speech_metadata").put("style", pace)));
            JSONObject body = new JSONObject()
                    .put("model", model)
                    .put("input", new JSONArray().put(new JSONObject()
                            .put("type", "user_input")
                            .put("content", new JSONArray().put(part))))
                    .put("response_format", new JSONObject().put("type", "audio"))
                    .put("generation_config", new JSONObject().put("speech_config",
                            new JSONArray().put(new JSONObject().put("voice", voice))))
                    .put("stream", true);
            c = (HttpURLConnection) new URL(STREAM).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod("POST");
            c.setRequestProperty("x-goog-api-key", key);
            c.setConnectTimeout(15000);
            c.setReadTimeout(90000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "text/event-stream");
            OutputStream os = c.getOutputStream();
            os.write(body.toString().getBytes(StandardCharsets.UTF_8));
            os.close();
            int code = c.getResponseCode();
            if (code == 400 || code == 404) { closeQuietly(c); return false; } // refused: caller retries without the pace
            if (code != 200) {
                String resp = readAll(c.getErrorStream());
                closeQuietly(c);
                throw providerError(code, resp, key);
            }
            InputStream in = c.getInputStream();
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
            boolean started = false, any = false;
            String line;
            while ((line = r.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("event:")) continue;
                if (line.startsWith("data:")) line = line.substring(5).trim();
                if (line.equals("[DONE]")) break;
                JSONObject j;
                try { j = new JSONObject(line); } catch (Exception bad) { continue; }
                JSONObject err = j.optJSONObject("error");
                if (err != null) throw new TtsException(TtsException.SERVER, err.optString("message", "stream error"));
                JSONObject delta = j.optJSONObject("delta");
                if (delta == null || !"audio".equals(delta.optString("type"))) continue;
                String d = delta.optString("data", "");
                if (d.isEmpty()) continue;
                byte[] pcm = B64.decode(d);
                if (pcm == null || pcm.length == 0) continue;
                if (!started) { sink.start(24000); started = true; } // streamed audio is 24 kHz mono 16-bit
                sink.write(pcm, 0, pcm.length);
                any = true;
                if (sink.stopped()) break;
            }
            r.close();
            return any;
        } catch (TtsException t) {
            throw t;
        } catch (java.net.SocketTimeoutException e) {
            throw new TtsException(TtsException.NETWORK, e.getMessage());
        } catch (IOException e) {
            throw new TtsException(TtsException.NETWORK, e.getMessage());
        } catch (Exception e) {
            throw new TtsException(TtsException.SERVER, String.valueOf(e.getMessage()));
        } finally {
            closeQuietly(c);
        }
    }

    private static void closeQuietly(HttpURLConnection c) {
        try { if (c != null) c.disconnect(); } catch (Throwable ignore) {}
    }

    public static Audio synthesizeRaw(String key, String model, String voice, String text) throws TtsException {
        return synthesizeAt(ENDPOINT, key, model, voice, text);
    }

    // Separate transport entry used by the local test; the app always uses Google's HTTPS endpoint.
    static Audio synthesizeAt(String endpoint, String key, String model, String voice, String text) throws TtsException {
        model = model == null ? "" : model.trim();
        if (model.startsWith("models/")) model = model.substring(7);
        if (!model.matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,127}"))
            throw new TtsException(TtsException.MODEL, null);
        if (key == null || key.trim().isEmpty()) throw new TtsException(TtsException.NO_KEY, null);
        if (key.indexOf('\r') >= 0 || key.indexOf('\n') >= 0)
            throw new TtsException(TtsException.BAD_KEY, null);
        final String transcript = model.startsWith("gemini-2.5-") && model.endsWith("-preview-tts")
                ? VERBATIM + text : text;
        HttpURLConnection c = null;
        try {
            JSONObject speech = new JSONObject().put("voiceConfig",
                    new JSONObject().put("prebuiltVoiceConfig",
                            new JSONObject().put("voiceName", voice)));
            JSONObject gen = new JSONObject()
                    .put("responseModalities", new JSONArray().put("AUDIO"))
                    .put("speechConfig", speech);
            JSONObject body = new JSONObject()
                    .put("contents", new JSONArray().put(new JSONObject()
                            .put("parts", new JSONArray().put(new JSONObject().put("text", transcript)))))
                    .put("generationConfig", gen);

            URL url = new URL(String.format(Locale.ROOT, endpoint, model));
            c = (HttpURLConnection) url.openConnection();
            c.setInstanceFollowRedirects(false);
            c.setRequestMethod("POST");
            c.setRequestProperty("x-goog-api-key", key);
            c.setConnectTimeout(15000);
            c.setReadTimeout(90000);
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            byte[] out = body.toString().getBytes(StandardCharsets.UTF_8);
            OutputStream os = c.getOutputStream();
            os.write(out);
            os.close();

            int code = c.getResponseCode();
            String resp = readAll(code == 200 ? c.getInputStream() : c.getErrorStream());
            if (code != 200) throw providerError(code, resp, key);
            JSONObject j = new JSONObject(resp);
            JSONArray parts = j.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts");
            for (int i = 0; i < parts.length(); i++) {
                JSONObject inline = parts.getJSONObject(i).optJSONObject("inlineData");
                if (inline == null) continue;
                Audio a = new Audio();
                String mime = inline.optString("mimeType", "");
                int r = mime.indexOf("rate=");
                if (r >= 0) {
                    try {
                        a.sampleRate = Integer.parseInt(mime.substring(r + 5).replaceAll("[^0-9].*$", ""));
                    } catch (Exception ignore) {}
                }
                a.pcm = B64.decode(inline.getString("data"));
                if (a.pcm == null || a.pcm.length == 0) throw new TtsException(TtsException.SERVER, "empty audio");
                return a;
            }
            throw new TtsException(TtsException.TRANSCRIPT, null);
        } catch (TtsException t) {
            throw t;
        } catch (java.net.UnknownHostException e) {
            throw new TtsException(TtsException.NETWORK, e.getMessage());
        } catch (java.net.SocketTimeoutException e) {
            throw new TtsException(TtsException.NETWORK, e.getMessage());
        } catch (java.net.ConnectException e) {
            throw new TtsException(TtsException.NETWORK, e.getMessage());
        } catch (IOException e) {
            throw new TtsException(TtsException.NETWORK, e.getMessage());
        } catch (Exception e) {
            throw new TtsException(TtsException.SERVER, String.valueOf(e.getMessage()));
        } finally {
            if (c != null) c.disconnect();
        }
    }

    static TtsException providerError(int http, String response, String key) {
        String status = "", reason = "", message = "";
        try {
            JSONObject error = new JSONObject(response).getJSONObject("error");
            status = error.optString("status", "");
            message = error.optString("message", "");
            JSONArray details = error.optJSONArray("details");
            if (details != null) for (int i = 0; i < details.length(); i++) {
                JSONObject item = details.optJSONObject(i);
                if (item != null && item.optString("@type", "").endsWith("/google.rpc.ErrorInfo")) {
                    reason = item.optString("reason", "");
                    if (!reason.isEmpty()) break;
                }
            }
        } catch (Exception ignored) { /* fall back to the transport status, never assume a bad key on 400 */ }
        final int category;
        if (http == 429 || "RESOURCE_EXHAUSTED".equals(status)) category = TtsException.QUOTA;
        else if ("API_KEY_INVALID".equals(reason) || "API_KEY_EXPIRED".equals(reason)
                || http == 401 || "UNAUTHENTICATED".equals(status)) category = TtsException.BAD_KEY;
        else if (http == 403 || "PERMISSION_DENIED".equals(status) || "SERVICE_DISABLED".equals(reason)
                || reason.startsWith("API_KEY_") || "ACCESS_TOKEN_SCOPE_INSUFFICIENT".equals(reason)) category = TtsException.ACCESS;
        else if (http == 404 || "NOT_FOUND".equals(status)) category = TtsException.MODEL;
        else if ((http == 400 || "INVALID_ARGUMENT".equals(status))
                && message.toLowerCase(Locale.ROOT).contains("model tried to generate text")) category = TtsException.TRANSCRIPT;
        else if (http == 400 || "INVALID_ARGUMENT".equals(status)) category = TtsException.REQUEST;
        else category = TtsException.SERVER;
        if (category == TtsException.QUOTA) {
            // the service says how long the limit lasts ("retryDelay": "65940s"); remember it
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"retryDelay\"\\s*:\\s*\"(\\d+)s\"").matcher(response == null ? "" : response);
            lastQuotaWaitSeconds = m.find() ? Long.parseLong(m.group(1)) : 0;
        }
        if (key != null && !key.isEmpty()) message = message.replace(key, "[redacted]");
        message = message.replaceAll("[\\p{Cntrl}]", " ").trim();
        if (message.length() > 400) message = message.substring(0, 400) + "…";
        return new TtsException(category, message.isEmpty() ? "HTTP " + http : message);
    }

    private static String readAll(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) b.write(buf, 0, n);
        return new String(b.toByteArray(), StandardCharsets.UTF_8);
    }
}
