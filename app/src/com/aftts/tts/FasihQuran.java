package com.aftts.tts;

/**
 * Qur'anic (Uthmani) text marks that a speech engine cannot say, handled the way Fasih 1.2 does in QuranPrep:
 * the pause signs become a comma so the voice pauses there, the small waw and yeh are the letters they stand for,
 * the verse-end sign is read as "آية" with its number, and the remaining small high marks are dropped rather than
 * said as stray sounds. The letter-to-sound rules for Uthmani spelling come with Fasih 1.2's language data.
 */
final class FasihQuran {
    private FasihQuran() {
    }

    private static final char[] PAUSE_SIGNS = {'\u06D6', '\u06D7', '\u06D8', '\u06D9', '\u06DA', '\u06DB', '\u06DC', '\u06DD'};

    private static final java.util.regex.Pattern QURANIC =
            java.util.regex.Pattern.compile("[\u0671\u06D2\u06D3\u06E5\u06E6\u06DD\u06E9\u08F0-\u08F2]");

    static String apply(String text) {
        if (text == null || text.isEmpty()) return text;
        // their own entry point: Qur'anic spelling becomes ordinary fully vowelled spelling that says the same thing
        if (QURANIC.matcher(text).find()) {
            try {
                String plain = org.pbt.fasih.QuranPrep.toPlain(text, true, true);
                if (plain != null && !plain.trim().isEmpty()) text = plain;
            } catch (Throwable ignored) {
            }
        }
        boolean any = false;
        for (int i = 0; i < text.length() && !any; i++) {
            char c = text.charAt(i);
            if ((c >= '\u06D6' && c <= '\u06ED') || c == '\u06DE' || c == '\u06E9') any = true;
        }
        if (!any) return text;

        StringBuilder b = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\u06D6': case '\u06D7': case '\u06D8': case '\u06D9': case '\u06DA': case '\u06DB':
                case '\u06DC': case '\u06DE':
                    b.append('\u060C');                       // a pause sign is a pause
                    break;
                case '\u06E9':
                    break;                                     // sajda mark: not said
                case '\u06DD':
                    b.append(" \u0622\u064A\u0629 ");        // end of a verse: "آية" and the number after it
                    break;
                case '\u06E5':
                    b.append('\u0648');                        // small waw is a waw
                    break;
                case '\u06E6':
                    b.append('\u064A');                        // small yeh is a yeh
                    break;
                default:
                    if (c >= '\u06DD' && c <= '\u06ED') break;  // the rest of the small high marks are not said
                    b.append(c);
            }
        }
        String out = b.toString();
        // ۝ ١٢٣ (end of verse with its number) is said as "آية" and the number
        out = out.replace("\u06DD", " آية ");
        return out;
    }
}
