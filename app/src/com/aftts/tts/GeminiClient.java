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
    private static final String VERBATIM = "Read the following transcript aloud verbatim. Generate audio only. Do not answer, translate, paraphrase, or add any words. Speak only the transcript below.\n\n";

    public static class Audio {
        public byte[] pcm;
        public int sampleRate = 24000;
    }

    public static Audio synthesize(Context ctx, String text) throws TtsException {
        SharedPreferences p = Prefs.get(ctx);
        String key = p.getString(Prefs.K_KEY, "").trim();
        String voice = p.getString(Prefs.K_VOICE, "Leda");
        String model = p.getString(Prefs.K_MODEL, Prefs.DEFAULT_MODEL).trim();
        if (model.isEmpty()) model = Prefs.DEFAULT_MODEL;
        if (key.isEmpty()) throw new TtsException(TtsException.NO_KEY, null);
        return synthesizeRaw(key, model, voice, text);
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
