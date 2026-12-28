package com.aftts.tts;

/** Offline-only recovery for saved selections that used a removed provider. */
final class RemovedVoice {
    static final String OFFLINE_ONLY = "removed-voice-offline-only";
    static final String UNAVAILABLE = "removed-voice-unavailable";

    static boolean id(String id) {
        return id != null && (id.startsWith("ms-") || id.startsWith("gr-") || id.startsWith("ap-") || id.equals("nt-22") || id.equals("nt-44"));
    }

    static boolean source(String source) {
        return source != null && source.startsWith("off:") && id(source.substring(4));
    }

    static String recover(String lang, String saved, Iterable<Catalog.Voice> catalog,
                          java.util.function.Predicate<String> installed) {
        String preferred = saved != null && saved.startsWith("off:") ? saved.substring(4) : "";
        String builtIn = "espeak-" + lang;
        String other = null;
        boolean eSpeak = false;
        for (Catalog.Voice v : catalog) {
            if (id(v.id) || !lang.equals(v.lang) || !installed.test(v.id)) continue;
            if (preferred.equals(v.id)) return "off:" + preferred;
            if (builtIn.equals(v.id)) eSpeak = true;
            else if (other == null || v.id.compareTo(other) < 0) other = v.id;
        }
        if (eSpeak) return "off:" + builtIn;
        return other == null ? UNAVAILABLE : "off:" + other;
    }
}
