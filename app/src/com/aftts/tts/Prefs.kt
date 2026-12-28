package com.aftts.tts

import android.content.Context
import android.content.SharedPreferences

object Prefs {
    const val NAME = "settings"
    const val K_KEY = "api_key"
    const val K_VOICE = "voice"
    const val K_MODEL = "model"
    const val K_DARK = "dark" // legacy
    const val K_THEME = "theme" // light, dark, system
    const val K_UI_LANG = "ui_lang" // "ar" or "en"
    const val DEFAULT_MODEL = "gemini-3.8-flash-lite-tts" // Google's fast read-aloud TTS model (2026)

    @JvmStatic
    fun get(c: Context): SharedPreferences = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    @JvmStatic
    fun theme(p: SharedPreferences): String {
        val t = p.getString(K_THEME, null)
        if (t != null) return t
        return if (p.getBoolean(K_DARK, false)) "dark" else "system"
    }

    @JvmStatic
    fun rate(p: SharedPreferences): Float = p.getFloat("rate", 1f)

    @JvmStatic
    fun pitch(p: SharedPreferences): Float = p.getFloat("pitch", 1f)

    @JvmStatic
    fun vol(p: SharedPreferences): Float = p.getFloat("vol", 1f)

    /** Source for a language: "gemini" or "off:<voiceId>". */
    @JvmStatic
    fun src(p: SharedPreferences, lang: String): String {
        val s = p.getString("src_$lang", "gemini")!!
        return if (s == "azure") "gemini" else s // Azure voices were removed in v4
    }

    @JvmStatic
    fun clearVoiceChoice(p: SharedPreferences, e: SharedPreferences.Editor, id: String) {
        e.remove("alias_$id").remove("spkv_$id")
        for (entry in p.all.entries) {
            val key = entry.key
            if ((key.startsWith("src_") || key.startsWith("rp_")) && "off:$id" == entry.value) e.remove(key)
        }
    }

    @JvmStatic
    fun spkFor(p: SharedPreferences, voiceId: String): Int = p.getInt("spkv_$voiceId", 0)

    /** User-chosen name for a downloaded voice, or the catalog name. */
    @JvmStatic
    fun displayName(p: SharedPreferences, v: Catalog.Voice): String {
        val a = p.getString("alias_" + v.id, "") ?: ""
        return if (a.isEmpty()) v.name else a
    }

    // ---- reading preferences (v7) ----
    const val K_RP_EMOJI = "rp_emoji"
    const val K_RP_NUMBER = "rp_number"
    const val K_RP_PUNCT = "rp_punct"
    const val K_RP_LEVEL = "rp_plevel"

    /** Voice source chosen for a kind of content: "auto", "gemini" or "off:<voiceId>". */
    @JvmStatic
    fun rpVoice(p: SharedPreferences, key: String): String = p.getString(key, "auto")!!

    /** Punctuation level: "all", "some" or "none" (default). */
    @JvmStatic
    fun punctLevel(p: SharedPreferences): String {
        val l = p.getString(K_RP_LEVEL, "none")
        return if (l == "all" || l == "some") l else "none"
    }

    /** A voice that failed to play a sample here; its Play button stays hidden. */
    @JvmStatic
    fun sampleBroken(p: SharedPreferences, id: String): Boolean = p.getBoolean("ns_$id", false)

    @JvmStatic
    fun markSampleBroken(p: SharedPreferences, id: String) {
        p.edit().putBoolean("ns_$id", true).apply()
    }

    /** A voice switched on inside a model file it shares with other voices. */
    @JvmStatic
    fun voiceOn(p: SharedPreferences, id: String): Boolean = p.getBoolean("ven_$id", true)

    @JvmStatic
    fun setVoiceOn(p: SharedPreferences, id: String, on: Boolean) {
        p.edit().putBoolean("ven_$id", on).apply()
    }
}
