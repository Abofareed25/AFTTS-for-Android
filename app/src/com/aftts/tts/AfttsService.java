package com.aftts.tts;

import android.media.AudioFormat;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;
import android.speech.tts.Voice;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AfttsService extends TextToSpeechService {
    private volatile boolean stopped = false;
    private String loadedLang = "ara";

    @Override
    public void onCreate() {
        super.onCreate();
        try { Catalog.ensureFasih(getApplicationContext()); Catalog.refreshFasihInBackground(getApplicationContext()); } catch (Throwable ignore) {}
    }

    @Override
    protected String[] onGetLanguage() { return new String[]{loadedLang, "", ""}; }

    @Override
    protected int onIsLanguageAvailable(String lang, String country, String variant) {
        if (lang == null) return TextToSpeech.LANG_NOT_SUPPORTED;
        if (lang.equals("ara") || lang.equals("ar") || lang.equals("eng") || lang.equals("en"))
            return TextToSpeech.LANG_COUNTRY_AVAILABLE;
        try { if (Espeak.supports(getApplicationContext(), lang)) return TextToSpeech.LANG_AVAILABLE; }
        catch (Throwable ignore) {} // a broken eSpeak must not take down language queries for the other voices
        return TextToSpeech.LANG_NOT_SUPPORTED;
    }

    @Override
    protected int onLoadLanguage(String lang, String country, String variant) {
        int r = onIsLanguageAvailable(lang, country, variant);
        if (r >= TextToSpeech.LANG_AVAILABLE && lang != null) loadedLang = lang;
        return r;
    }


    // ---- system voice list (Settings > Text-to-speech, TextToSpeech.getVoices) ----
    static final String V_AR = "aftts-ar", V_EN = "aftts-en";

    private Voice mk(String name, Locale loc, boolean fasih) {
        Set<String> feats = new HashSet<>();
        return new Voice(name, loc, fasih ? 400 : 300, 200, false, feats);
    }

    @Override
    public List<Voice> onGetVoices() {
        List<Voice> out = new ArrayList<>();
        out.add(mk(V_AR, new Locale("ar"), false));
        out.add(mk(V_EN, new Locale("en", "US"), false));
        // the built-in eSpeak voices are selectable system voices once installed on the eSpeak screen
        if (ModelStore.installed(getApplicationContext(), "espeak-ar")) out.add(mk("espeak-ar", new Locale("ar"), false));
        if (ModelStore.installed(getApplicationContext(), "espeak-en")) out.add(mk("espeak-en", new Locale("en", "US"), false));
        try {
            java.util.Set<String> el = Espeak.languages(getApplicationContext());
            if (el != null) for (String iso1 : el)
                if (!iso1.equals("ar") && !iso1.equals("en"))
                    out.add(mk("espeak-sys-" + iso1, new Locale(iso1), false));
        } catch (Throwable ignore) {}
        try {
            Catalog.ensureFasih(getApplicationContext());
            for (Catalog.Voice v : new ArrayList<>(Catalog.ALL))
                if ((v.type == Catalog.RHVOICE || v.type == Catalog.TINYVOCA || v.type == Catalog.PHONON || v.type == Catalog.CADENCE || v.type == Catalog.MMSAR || v.type == Catalog.SUPERT || v.type == Catalog.POCKET) && ModelStore.installed(getApplicationContext(), v.id))
                    out.add(mk(v.id, v.localeTag!=null?Locale.forLanguageTag(v.localeTag):v.lang.equals("ar")?new Locale("ar"):new Locale("en", "US"), true));
        } catch (Throwable ignore) {}
        return out;
    }

    @Override
    public int onIsValidVoiceName(String name) {
        if (name == null) return TextToSpeech.ERROR;
        if (RemovedVoice.id(name)) {
            android.content.Context c = getApplicationContext();
            Catalog.ensureFasih(c);
            return RemovedVoice.UNAVAILABLE.equals(Synth.recoverRemoved(c, Prefs.get(c), Synth.langOf(loadedLang)))
                    ? TextToSpeech.ERROR : TextToSpeech.SUCCESS;
        }
        for (Voice v : onGetVoices()) if (v.getName().equals(name)) return TextToSpeech.SUCCESS;
        return TextToSpeech.ERROR;
    }

    @Override
    public int onLoadVoice(String name) {
        if (onIsValidVoiceName(name) != TextToSpeech.SUCCESS) return TextToSpeech.ERROR;
        if (name != null && name.startsWith("espeak-sys-")) {
            try { loadedLang = new Locale(name.substring("espeak-sys-".length())).getISO3Language(); }
            catch (Throwable t) { loadedLang = name.substring("espeak-sys-".length()); }
            return TextToSpeech.SUCCESS;
        }
        if (RemovedVoice.id(name)) return TextToSpeech.SUCCESS;
        loadedLang = langOfVoiceName(name).equals("ar") ? "ara" : "eng";
        return TextToSpeech.SUCCESS;
    }

    @Override
    public String onGetDefaultVoiceNameFor(String lang, String country, String variant) {
        if (lang == null) return null;
        String l = Synth.langOf(lang);
        boolean known = lang.equals("ara") || lang.equals("ar") || lang.equals("eng") || lang.equals("en") || lang.startsWith("ar") || lang.startsWith("en");
        if (known) return l.equals("ar") ? V_AR : V_EN;
        try { if (Espeak.supports(getApplicationContext(), lang)) return "espeak-sys-" + Espeak.iso1(lang); }
        catch (Throwable ignore) {}
        return null;
    }

    private static String langOfVoiceName(String name) {
        if (name == null) return "en";
        if (name.equals(V_AR)) return "ar";
        if (name.equals(V_EN)) return "en";
        if (name.startsWith("espeak-sys-")) return name.substring("espeak-sys-".length());
        Catalog.Voice v = Catalog.find(name);
        return v != null ? v.lang : "en";
    }

    @Override
    protected void onStop() { stopped = true; TinyVoca.cancelStopped(); }

    @Override
    protected void onSynthesizeText(SynthesisRequest request, final SynthesisCallback callback) {
        stopped = false;
        try { Catalog.ensureFasih(getApplicationContext()); } catch (Throwable ignore) {}
        CharSequence cs = request.getCharSequenceText();
        String text = cs != null ? cs.toString() : "";
        if (text.trim().isEmpty()) {
            try { callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1); callback.done(); } catch (Throwable t) {}
            return;
        }
        final boolean[] started = {false};
        try {
            String lang = Synth.langOf(request.getLanguage());
            float speed = request.getSpeechRate() / 100f;
            if (speed < 0.4f) speed = 0.4f;
            if (speed > 2.5f) speed = 2.5f;
            float pitch = request.getPitch() / 100f;
            if (pitch < 0.5f) pitch = 0.5f;
            if (pitch > 2f) pitch = 2f;
            String vn = request.getVoiceName();
            boolean espeakVoice = vn != null && vn.startsWith("espeak-sys-");
            String reqLang = request.getLanguage();
            boolean otherLang = !espeakVoice && reqLang != null
                    && !(reqLang.startsWith("ar") || reqLang.startsWith("en") || reqLang.equals("ara") || reqLang.equals("eng"))
                    && Espeak.supports(getApplicationContext(), reqLang);
            if (espeakVoice || otherLang) {
                // a language only eSpeak covers: speak the request directly, no Arabic/English splitting
                String ev = espeakVoice ? vn.substring("espeak-sys-".length()) : Espeak.iso1(reqLang);
                Espeak.speak(getApplicationContext(), ev, speed, text, new Offline.Sink() {
                    public void start(int rate) {
                        callback.start(rate, AudioFormat.ENCODING_PCM_16BIT, 1);
                        started[0] = true;
                    }
                    public void write(byte[] pcm, int off, int len) {
                        int max = callback.getMaxBufferSize();
                        if (max < 1024) max = 4096;
                        int o = off, end = off + len;
                        while (o < end && !stopped) {
                            int n = Math.min(max, end - o);
                            callback.audioAvailable(pcm, o, n);
                            o += n;
                        }
                    }
                    public boolean stopped() { return stopped; }
                });
                if (!started[0]) callback.start(22050, AudioFormat.ENCODING_PCM_16BIT, 1);
                callback.done();
                return;
            }
            String forced = RemovedVoice.id(vn) ? vn : (vn != null && (vn.startsWith("fasih-") || vn.startsWith("espeak-") || TinyVoca.id(vn) || Phonon.id(vn)) && ModelStore.installed(getApplicationContext(), vn)) ? vn : null;
            if (forced != null) { Catalog.Voice fv = Catalog.find(forced); if (fv != null) lang = fv.lang; }
            Synth.speak(getApplicationContext(), text, lang, speed, pitch, forced, new Offline.Sink() {
                public void start(int rate) {
                    callback.start(rate, AudioFormat.ENCODING_PCM_16BIT, 1);
                    started[0] = true;
                }
                public void write(byte[] pcm, int off, int len) {
                    int max = callback.getMaxBufferSize();
                    if (max < 1024) max = 4096;
                    int o = off, end = off + len;
                    while (o < end && !stopped) {
                        int n = Math.min(max, end - o);
                        callback.audioAvailable(pcm, o, n);
                        o += n;
                    }
                }
                public boolean stopped() { return stopped; }
            });
            if (!started[0]) callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1); // nothing speakable (e.g. only punctuation): silence
            callback.done();
        } catch (Throwable t) {
            try { callback.error(); } catch (Throwable ignore) {}
        }
    }
}
