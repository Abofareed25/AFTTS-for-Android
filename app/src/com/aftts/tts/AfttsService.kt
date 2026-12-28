package com.aftts.tts

import android.media.AudioFormat
import android.speech.tts.SynthesisCallback
import android.speech.tts.SynthesisRequest
import android.speech.tts.TextToSpeech
import android.speech.tts.TextToSpeechService
import android.speech.tts.Voice
import java.util.ArrayList
import java.util.HashSet
import java.util.Locale

class AfttsService : TextToSpeechService() {
    @Volatile private var stopped = false
    private var loadedLang = "ara"

    override fun onCreate() {
        super.onCreate()
        try {
            Catalog.ensureFasih(applicationContext)
            Catalog.refreshFasihInBackground(applicationContext)
        } catch (ignore: Throwable) {}
    }

    override fun onGetLanguage(): Array<String> = arrayOf(loadedLang, "", "")

    override fun onIsLanguageAvailable(lang: String?, country: String?, variant: String?): Int {
        if (lang == null) return TextToSpeech.LANG_NOT_SUPPORTED
        if (lang == "ara" || lang == "ar" || lang == "eng" || lang == "en")
            return TextToSpeech.LANG_COUNTRY_AVAILABLE
        try {
            if (Espeak.supports(applicationContext, lang)) return TextToSpeech.LANG_AVAILABLE
        } catch (ignore: Throwable) {} // a broken eSpeak must not take down language queries for the other voices
        return TextToSpeech.LANG_NOT_SUPPORTED
    }

    override fun onLoadLanguage(lang: String?, country: String?, variant: String?): Int {
        val r = onIsLanguageAvailable(lang, country, variant)
        if (r >= TextToSpeech.LANG_AVAILABLE && lang != null) loadedLang = lang
        return r
    }

    // ---- system voice list (Settings > Text-to-speech, TextToSpeech.getVoices) ----
    private fun mk(name: String, loc: Locale, fasih: Boolean): Voice {
        val feats = HashSet<String>()
        return Voice(name, loc, if (fasih) 400 else 300, 200, false, feats)
    }

    override fun onGetVoices(): MutableList<Voice> {
        val out = ArrayList<Voice>()
        out.add(mk(V_AR, Locale("ar"), false))
        out.add(mk(V_EN, Locale("en", "US"), false))
        // the built-in eSpeak voices are selectable system voices once installed on the eSpeak screen
        if (ModelStore.installed(applicationContext, "espeak-ar")) out.add(mk("espeak-ar", Locale("ar"), false))
        if (ModelStore.installed(applicationContext, "espeak-en")) out.add(mk("espeak-en", Locale("en", "US"), false))
        try {
            val el = Espeak.languages(applicationContext)
            if (el != null) for (iso1 in el)
                if (iso1 != "ar" && iso1 != "en")
                    out.add(mk("espeak-sys-$iso1", Locale(iso1), false))
        } catch (ignore: Throwable) {}
        try {
            Catalog.ensureFasih(applicationContext)
            for (v in ArrayList(Catalog.ALL))
                if ((v.type == Catalog.RHVOICE || v.type == Catalog.TINYVOCA || v.type == Catalog.PHONON || v.type == Catalog.CADENCE || v.type == Catalog.MMSAR || v.type == Catalog.SUPERT || v.type == Catalog.POCKET) && ModelStore.installed(applicationContext, v.id))
                    out.add(mk(v.id, if (v.localeTag != null) Locale.forLanguageTag(v.localeTag) else if (v.lang == "ar") Locale("ar") else Locale("en", "US"), true))
        } catch (ignore: Throwable) {}
        return out
    }

    override fun onIsValidVoiceName(name: String?): Int {
        if (name == null) return TextToSpeech.ERROR
        if (RemovedVoice.id(name)) {
            val c = applicationContext
            Catalog.ensureFasih(c)
            return if (RemovedVoice.UNAVAILABLE == Synth.recoverRemoved(c, Prefs.get(c), Synth.langOf(loadedLang)))
                TextToSpeech.ERROR else TextToSpeech.SUCCESS
        }
        for (v in onGetVoices()) if (v.name == name) return TextToSpeech.SUCCESS
        return TextToSpeech.ERROR
    }

    override fun onLoadVoice(name: String?): Int {
        if (onIsValidVoiceName(name) != TextToSpeech.SUCCESS) return TextToSpeech.ERROR
        if (name != null && name.startsWith("espeak-sys-")) {
            try {
                loadedLang = Locale(name.substring("espeak-sys-".length)).getISO3Language()
            } catch (t: Throwable) {
                loadedLang = name.substring("espeak-sys-".length)
            }
            return TextToSpeech.SUCCESS
        }
        if (RemovedVoice.id(name)) return TextToSpeech.SUCCESS
        loadedLang = if (langOfVoiceName(name) == "ar") "ara" else "eng"
        return TextToSpeech.SUCCESS
    }

    override fun onGetDefaultVoiceNameFor(lang: String?, country: String?, variant: String?): String? {
        if (lang == null) return null
        val l = Synth.langOf(lang)
        val known = lang == "ara" || lang == "ar" || lang == "eng" || lang == "en" || lang.startsWith("ar") || lang.startsWith("en")
        if (known) return if (l == "ar") V_AR else V_EN
        try {
            if (Espeak.supports(applicationContext, lang)) return "espeak-sys-" + Espeak.iso1(lang)
        } catch (ignore: Throwable) {}
        return null
    }

    private fun langOfVoiceName(name: String?): String {
        if (name == null) return "en"
        if (name == V_AR) return "ar"
        if (name == V_EN) return "en"
        if (name.startsWith("espeak-sys-")) return name.substring("espeak-sys-".length)
        val v = Catalog.find(name)
        return if (v != null) v.lang else "en"
    }

    override fun onStop() {
        stopped = true
        TinyVoca.cancelStopped()
    }

    override fun onSynthesizeText(request: SynthesisRequest, callback: SynthesisCallback) {
        stopped = false
        try { Catalog.ensureFasih(applicationContext) } catch (ignore: Throwable) {}
        val cs = request.charSequenceText
        val text = cs?.toString() ?: ""
        if (text.trim().isEmpty()) {
            try { callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1); callback.done() } catch (t: Throwable) {}
            return
        }
        val started = booleanArrayOf(false)
        try {
            var lang = Synth.langOf(request.language)
            var speed = request.speechRate / 100f
            if (speed < 0.4f) speed = 0.4f
            if (speed > 2.5f) speed = 2.5f
            var pitch = request.pitch / 100f
            if (pitch < 0.5f) pitch = 0.5f
            if (pitch > 2f) pitch = 2f
            val vn = request.voiceName
            val espeakVoice = vn != null && vn.startsWith("espeak-sys-")
            val reqLang = request.language
            val otherLang = !espeakVoice && reqLang != null &&
                    !(reqLang.startsWith("ar") || reqLang.startsWith("en") || reqLang == "ara" || reqLang == "eng") &&
                    Espeak.supports(applicationContext, reqLang)
            if (espeakVoice || otherLang) {
                // a language only eSpeak covers: speak the request directly, no Arabic/English splitting
                val ev = if (espeakVoice) vn!!.substring("espeak-sys-".length) else Espeak.iso1(reqLang!!)
                Espeak.speak(applicationContext, ev, speed, text, object : Offline.Sink {
                    override fun start(rate: Int) {
                        callback.start(rate, AudioFormat.ENCODING_PCM_16BIT, 1)
                        started[0] = true
                    }
                    override fun write(pcm: ByteArray, off: Int, len: Int) {
                        var max = callback.maxBufferSize
                        if (max < 1024) max = 4096
                        var o = off
                        val end = off + len
                        while (o < end && !stopped) {
                            val n = Math.min(max, end - o)
                            callback.audioAvailable(pcm, o, n)
                            o += n
                        }
                    }
                    override fun stopped(): Boolean = stopped
                })
                if (!started[0]) callback.start(22050, AudioFormat.ENCODING_PCM_16BIT, 1)
                callback.done()
                return
            }
            val forced = if (RemovedVoice.id(vn)) vn
                else if (vn != null && (vn.startsWith("fasih-") || vn.startsWith("espeak-") || TinyVoca.id(vn) || Phonon.id(vn)) && ModelStore.installed(applicationContext, vn)) vn
                else null
            if (forced != null) {
                val fv = Catalog.find(forced)
                if (fv != null) lang = fv.lang
            }
            Synth.speak(applicationContext, text, lang, speed, pitch, forced, object : Offline.Sink {
                override fun start(rate: Int) {
                    callback.start(rate, AudioFormat.ENCODING_PCM_16BIT, 1)
                    started[0] = true
                }
                override fun write(pcm: ByteArray, off: Int, len: Int) {
                    var max = callback.maxBufferSize
                    if (max < 1024) max = 4096
                    var o = off
                    val end = off + len
                    while (o < end && !stopped) {
                        val n = Math.min(max, end - o)
                        callback.audioAvailable(pcm, o, n)
                        o += n
                    }
                }
                override fun stopped(): Boolean = stopped
            })
            if (!started[0]) callback.start(24000, AudioFormat.ENCODING_PCM_16BIT, 1) // nothing speakable (e.g. only punctuation): silence
            callback.done()
        } catch (t: Throwable) {
            try { callback.error() } catch (ignore: Throwable) {}
        }
    }

    companion object {
        const val V_AR = "aftts-ar"
        const val V_EN = "aftts-en"
    }
}
