package com.aftts.tts;

import java.util.HashMap;
import java.util.Map;

/**
 * Names for single Arabic letters, for keyboard (TalkBack character) echo.
 * A bare letter ("ا", "ب") reaches the Fasih Arabic rules without vowels and came out as a
 * fraction-of-a-second grunt ("a", "b") or silence. When the whole utterance is one letter we
 * say its fully vowelled name instead ("أَلِف", "بَاء"), which the engine reads clearly at any rate.
 * Pure Java so it can be tested off-device.
 */
public class Letters {
    private static final Map<Integer, String> NAMES = new HashMap<>();
    private static void n(int c, String name) { NAMES.put(c, name); }
    static {
        n(0x0621, "هَمْزَة");            // ء
        n(0x0622, "أَلِف مَدَّة");        // آ
        n(0x0623, "أَلِف هَمْزَة فَوْق"); // أ
        n(0x0624, "هَمْزَة عَلَى وَاو");  // ؤ
        n(0x0625, "أَلِف هَمْزَة تَحْت"); // إ
        n(0x0626, "هَمْزَة عَلَى يَاء");  // ئ
        n(0x0627, "أَلِف");              // ا
        n(0x0628, "بَاء");               // ب
        n(0x0629, "تَاء مَرْبُوطَة");     // ة
        n(0x062A, "تَاء");               // ت
        n(0x062B, "ثَاء");               // ث
        n(0x062C, "جِيم");               // ج
        n(0x062D, "حَاء");               // ح
        n(0x062E, "خَاء");               // خ
        n(0x062F, "دَال");               // د
        n(0x0630, "ذَال");               // ذ
        n(0x0631, "رَاء");               // ر
        n(0x0632, "زَاي");               // ز
        n(0x0633, "سِين");               // س
        n(0x0634, "شِين");               // ش
        n(0x0635, "صَاد");               // ص
        n(0x0636, "ضَاد");               // ض
        n(0x0637, "طَاء");               // ط
        n(0x0638, "ظَاء");               // ظ
        n(0x0639, "عَيْن");              // ع
        n(0x063A, "غَيْن");              // غ
        n(0x0640, "تَطْوِيل");            // ـ (tatweel key)
        n(0x0641, "فَاء");               // ف
        n(0x0642, "قَاف");               // ق
        n(0x0643, "كَاف");               // ك
        n(0x0644, "لَام");               // ل
        n(0x0645, "مِيم");               // م
        n(0x0646, "نُون");               // ن
        n(0x0647, "هَاء");               // ه
        n(0x0648, "وَاو");               // و
        n(0x0649, "أَلِف مَقْصُورَة");    // ى
        n(0x064A, "يَاء");               // ي
        n(0x0671, "أَلِف وَصْل");         // ٱ
        // Extended letters the Fasih rules cannot read themselves: say the base letter's name.
        n(0x067E, "بَاء");               // پ
        n(0x0686, "جِيم");               // چ
        n(0x06A4, "فَاء");               // ڤ
        n(0x06AF, "كَاف");               // گ
        // Lam-alef ligatures (presentation forms some keyboards produce directly).
        n(0xFEF5, "لَام أَلِف مَدَّة");   // ﻵ
        n(0xFEF6, "لَام أَلِف مَدَّة");   // ﻶ
        n(0xFEF7, "لَام أَلِف هَمْزَة");  // ﻷ
        n(0xFEF8, "لَام أَلِف هَمْزَة");  // ﻸ
        n(0xFEF9, "لَام أَلِف هَمْزَة");  // ﻹ
        n(0xFEFA, "لَام أَلِف هَمْزَة");  // ﻺ
        n(0xFEFB, "لَام أَلِف");         // ﻻ
        n(0xFEFC, "لَام أَلِف");         // ﻼ
    }

    private static boolean isMark(int c) {
        return (c >= 0x064B && c <= 0x0652) || c == 0x0670 || (c >= 0x0653 && c <= 0x0655) || c == 0x06D6 || c == 0x06D7 || c == 0x06D8 || c == 0x06D9 || c == 0x06DA || c == 0x06DB || c == 0x06DC || c == 0x06DF || c == 0x06E0 || c == 0x06E1 || c == 0x06E2 || c == 0x06E3 || c == 0x06E4 || c == 0x06E7 || c == 0x06E8 || c == 0x06EA || c == 0x06EB || c == 0x06EC || c == 0x06ED;
    }

    /** The letter's vowelled name, or null if it has none. */
    public static String nameOf(int c) { return NAMES.get(c); }

    /**
     * If text is exactly one nameable Arabic letter, ignoring surrounding whitespace and any
     * combining vowel marks, return its name (fully vowelled, ready for the Fasih rules).
     * Anything longer or not a known letter returns null, and the caller reads it as before,
     * so a lone "و" inside a sentence is only affected when the whole request is that letter.
     */
    public static String expandSingle(String text) {
        if (text == null) return null;
        String t = text.trim();
        if (t.isEmpty()) return null;
        int base = -1;
        boolean seen = false;
        for (int i = 0; i < t.length(); ) {
            int c = t.codePointAt(i);
            i += Character.charCount(c);
            if (isMark(c)) continue; // marks typed after the letter echo with it
            if (seen) return null;   // a second real character: not single-letter echo
            seen = true;
            base = c;
        }
        if (!seen) return null;      // only marks / nothing speakable
        return nameOf(base);
    }
}
