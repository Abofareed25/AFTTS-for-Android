package com.aftts.tts;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    public static final String NAME = "settings";
    public static final String K_KEY = "api_key";
    public static final String K_VOICE = "voice";
    public static final String K_MODEL = "model";
    public static final String K_DARK = "dark"; // legacy
    public static final String K_THEME = "theme"; // light, dark, system
    public static final String K_UI_LANG = "ui_lang"; // "ar" or "en"
    public static final String DEFAULT_MODEL = "gemini-2.5-flash-preview-tts";

    public static SharedPreferences get(Context c) {
        return c.getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }
    public static String theme(SharedPreferences p) {
        String t = p.getString(K_THEME, null);
        if (t != null) return t;
        return p.getBoolean(K_DARK, false) ? "dark" : "system";
    }
    public static float rate(SharedPreferences p) { return p.getFloat("rate", 1f); }
    public static float pitch(SharedPreferences p) { return p.getFloat("pitch", 1f); }
    public static float vol(SharedPreferences p) { return p.getFloat("vol", 1f); }
    /** Source for a language: "gemini" or "off:<voiceId>". */
    public static String src(SharedPreferences p, String lang) {
        String s = p.getString("src_" + lang, "gemini");
        return s.equals("azure") ? "gemini" : s; // Azure voices were removed in v4
    }
    static void clearVoiceChoice(SharedPreferences p,SharedPreferences.Editor e,String id){
        e.remove("alias_"+id).remove("spkv_"+id);
        for(java.util.Map.Entry<String,?> entry:p.getAll().entrySet()){
            String key=entry.getKey();if((key.startsWith("src_")||key.startsWith("rp_"))&&("off:"+id).equals(entry.getValue()))e.remove(key);
        }
    }
    public static int spkFor(SharedPreferences p, String voiceId) { return p.getInt("spkv_" + voiceId, 0); }
    /** User-chosen name for a downloaded voice, or the catalog name. */
    public static String displayName(SharedPreferences p, Catalog.Voice v) {
        String a = p.getString("alias_" + v.id, "");
        return a.isEmpty() ? v.name : a;
    }

    // ---- reading preferences (v7) ----
    public static final String K_RP_EMOJI = "rp_emoji", K_RP_NUMBER = "rp_number", K_RP_PUNCT = "rp_punct", K_RP_LEVEL = "rp_plevel";

    /** Voice source chosen for a kind of content: "auto", "gemini" or "off:<voiceId>". */
    public static String rpVoice(SharedPreferences p, String key) { return p.getString(key, "auto"); }
    /** Punctuation level: "all", "some" or "none" (default). */
    public static String punctLevel(SharedPreferences p) {
        String l = p.getString(K_RP_LEVEL, "none");
        return (l.equals("all") || l.equals("some")) ? l : "none";
    }
}
